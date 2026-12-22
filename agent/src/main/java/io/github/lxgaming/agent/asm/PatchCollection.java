/*
 * Copyright 2022 Alex Thomson
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.lxgaming.agent.asm;

import com.typesafe.config.Config;
import io.github.lxgaming.agent.asm.annotation.Clear;
import io.github.lxgaming.agent.asm.annotation.Setting;
import io.github.lxgaming.agent.asm.annotation.Visit;
import io.github.lxgaming.agent.asm.annotation.VisitAbstractInsn;
import io.github.lxgaming.agent.asm.annotation.VisitFieldInsn;
import io.github.lxgaming.agent.asm.annotation.VisitInsn;
import io.github.lxgaming.agent.asm.annotation.VisitMethod;
import io.github.lxgaming.agent.asm.annotation.VisitMethodInsn;
import io.github.lxgaming.agent.asm.annotation.VisitTypeInsn;
import io.github.lxgaming.agent.asm.exception.PatchException;
import io.github.lxgaming.agent.asm.model.PatchDescriptor;
import io.github.lxgaming.agent.asm.util.ASMUtils;
import io.github.lxgaming.agent.asm.util.PatchUtils;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.annotation.Annotation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;

public class PatchCollection {

    protected static final MethodHandles.Lookup LOOKUP;
    protected static final Map<Class<? extends Annotation>, Class<?>[]> MAPPINGS;
    protected static final Map<Class<? extends Annotation>, Class<?>[]> INSN_MAPPINGS;

    static {
        LOOKUP = MethodHandles.lookup();

        MAPPINGS = new LinkedHashMap<>();
        MAPPINGS.put(VisitMethod.class, new Class[]{ClassNode.class, MethodNode.class});

        INSN_MAPPINGS = new LinkedHashMap<>();
        INSN_MAPPINGS.put(VisitAbstractInsn.class, new Class[]{ClassNode.class, MethodNode.class, AbstractInsnNode.class});
        INSN_MAPPINGS.put(VisitInsn.class, new Class[]{ClassNode.class, MethodNode.class, InsnNode.class});
        INSN_MAPPINGS.put(VisitTypeInsn.class, new Class[]{ClassNode.class, MethodNode.class, TypeInsnNode.class});
        INSN_MAPPINGS.put(VisitFieldInsn.class, new Class[]{ClassNode.class, MethodNode.class, FieldInsnNode.class});
        INSN_MAPPINGS.put(VisitMethodInsn.class, new Class[]{ClassNode.class, MethodNode.class, MethodInsnNode.class});
    }

    protected final Logger logger;
    protected final Collection<Class<?>> classes;
    protected final Collection<PatchDescriptor> descriptors;
    protected final @Nullable Config config;

    public PatchCollection(Config config) {
        this(new HashSet<>(), new LinkedHashSet<>(), config);
    }

    protected PatchCollection(Collection<Class<?>> classes, Collection<PatchDescriptor> descriptors,
        @Nullable Config config) {
        this.logger = LoggerFactory.getLogger(getClass());
        this.classes = classes;
        this.descriptors = descriptors;
        this.config = config;
    }

    /**
     * Clears the patches from this {@link PatchCollection}.
     */
    public void clear() {
        descriptors.clear();
    }

    /**
     * Creates a {@link PatchClassFileTransformer} containing the patches from this {@link PatchCollection}.
     *
     * @return the default {@link PatchClassFileTransformer} implementation
     */
    public PatchClassFileTransformer buildClassFileTransformer() {
        return new PatchClassFileTransformer(buildTransformer());
    }

    /**
     * Creates a {@link PatchClassLoader} containing the patches from this {@link PatchCollection}.
     *
     * @return the default {@link PatchClassLoader} implementation
     */
    public PatchClassLoader buildClassLoader() {
        return new PatchClassLoader(buildTransformer());
    }

    /**
     * Creates a {@link PatchClassLoader} containing the patches from this {@link PatchCollection}.
     *
     * @param parent The parent {@link ClassLoader}
     * @return the default {@link PatchClassLoader} implementation
     */
    public PatchClassLoader buildClassLoader(@Nullable ClassLoader parent) {
        return new PatchClassLoader(parent, buildTransformer());
    }

    /**
     * Creates a {@link PatchTransformer} containing the patches from this {@link PatchCollection}.
     *
     * @return the default {@link PatchTransformer} implementation
     */
    public PatchTransformer buildTransformer() {
        return new PatchTransformer(new LinkedHashSet<>(descriptors), config);
    }

    /**
     * Registers patches of the class specified in {@code patchClass},
     * which must be annotated with {@link Visit}.
     *
     * @param patchClass The patch class
     * @return {@code true} if the specified patch class is successfully registered, otherwise {@code false}
     */
    public boolean register(Class<?> patchClass) {
        try {
            add(patchClass);
            logger.debug("Registered {}", patchClass);
            return true;
        } catch (Throwable t) {
            logger.error("Encountered an error while registering {}", patchClass, t);
            return false;
        }
    }

    /**
     * Adds patches of the class specified in {@code patchClass},
     * which must be annotated with {@link Visit}.
     *
     * @param patchClass The patch class
     * @return this {@link PatchCollection} for chaining
     * @throws Exception if an exception was encountered while adding
     */
    public PatchCollection add(Class<?> patchClass) throws Exception {
        if (classes.contains(patchClass)) {
            throw new IllegalArgumentException(String.format(
                "%s is already registered",
                patchClass
            ));
        }

        classes.add(patchClass);

        if (!patchClass.isAnnotationPresent(Visit.class) && !patchClass.isAnnotationPresent(Visit.List.class)) {
            throw new PatchException(String.format(
                "Invalid class %s! Missing visitor annotation",
                patchClass.getName()
            ));
        }

        Object instance = createInstance(patchClass);

        Collection<PatchDescriptor> descriptors = getDescriptors(patchClass, instance);
        if (descriptors.isEmpty()) {
            throw new PatchException(String.format(
                "Invalid class %s! Missing descriptors",
                patchClass.getName()
            ));
        }

        Class<?> clazz = patchClass;
        while (clazz != null && clazz != Object.class) {
            setFields(clazz, instance);
            clazz = clazz.getSuperclass();
        }

        this.descriptors.addAll(descriptors);
        return this;
    }

    protected @Nullable Object createInstance(Class<?> patchClass) throws ReflectiveOperationException {
        if (Modifier.isAbstract(patchClass.getModifiers()) || Modifier.isInterface(patchClass.getModifiers())) {
            return null;
        }

        Constructor<?> constructor = patchClass.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    protected void setFields(Class<?> clazz, @Nullable Object instance) throws ReflectiveOperationException {
        if (config == null) {
            return;
        }

        for (Field field : clazz.getDeclaredFields()) {
            Setting setting = PatchUtils.getSetting(field);
            if (setting == null) {
                continue;
            }

            Object value = config.getValue(setting.value()).unwrapped();
            if (value == null) {
                continue;
            }

            if (!PatchUtils.isAssignable(field.getType(), value.getClass())) {
                throw new PatchException(String.format(
                    "Invalid assignment %s.%s! Expected %s but found %s",
                    clazz.getName(),
                    field.getName(),
                    value.getClass().getName(),
                    field.getType().getName()
                ));
            }

            if (!Modifier.isStatic(field.getModifiers()) && instance == null) {
                throw new PatchException(String.format(
                    "Invalid field %s.%s! Expected static but found instance",
                    clazz.getName(),
                    field.getName()
                ));
            }

            if (Modifier.isFinal(field.getModifiers())) {
                if (Modifier.isStatic(field.getModifiers())) {
                    throw new PatchException(String.format(
                        "Invalid field %s.%s! Compile-time constant",
                        clazz.getName(),
                        field.getName()
                    ));
                }

                Field modifiersField = Field.class.getDeclaredField("modifiers");
                modifiersField.setAccessible(true);
                modifiersField.setInt(field, field.getModifiers() & ~Modifier.FINAL);
            }

            field.setAccessible(true);
            field.set(instance, value);
        }
    }

    protected Collection<PatchDescriptor> getDescriptors(Class<?> clazz, @Nullable Object instance)
        throws IllegalAccessException {
        Visit[] visits = clazz.getDeclaredAnnotationsByType(Visit.class);
        if (visits.length == 0) {
            throw new PatchException(String.format(
                "Invalid class %s! Missing visitor annotation",
                clazz.getName()
            ));
        }

        Collection<PatchDescriptor> descriptors = new ArrayList<>();
        for (Method method : clazz.getDeclaredMethods()) {
            VisitMethod[] visitMethods = method.getDeclaredAnnotationsByType(VisitMethod.class);
            if (visitMethods.length == 0) {
                continue;
            }

            Annotation visitInsn = null;
            for (Class<? extends Annotation> annotationClass : INSN_MAPPINGS.keySet()) {
                Annotation annotation = method.getDeclaredAnnotation(annotationClass);
                if (annotation == null) {
                    continue;
                }

                if (visitInsn != null) {
                    throw new PatchException(String.format(
                        "Invalid annotations on %s.%s! Cannot have multiple instruction visitors",
                        clazz.getName(),
                        method.getName()
                    ));
                }

                visitInsn = annotation;
            }

            for (Visit visit : visits) {
                for (VisitMethod visitMethod : visitMethods) {
                    descriptors.add(createDescriptor(clazz, method, instance, visit, visitMethod, visitInsn));
                }
            }
        }

        return descriptors;
    }

    protected PatchDescriptor createDescriptor(Class<?> clazz, Method method, @Nullable Object instance, Visit visit,
        VisitMethod visitMethod, @Nullable Annotation visitInsn) throws IllegalAccessException {
        if (Modifier.isAbstract(method.getModifiers())) {
            throw new PatchException(String.format(
                "Invalid method %s.%s! Cannot be abstract",
                clazz.getName(),
                method.getName()
            ));
        }

        if (!Modifier.isStatic(method.getModifiers()) && instance == null) {
            throw new PatchException(String.format(
                "Invalid method %s.%s! Expected static but found instance",
                clazz.getName(),
                method.getName()
            ));
        }

        Class<?> annotationType;
        Class<?>[] parameterTypes;
        if (visitInsn != null) {
            annotationType = visitInsn.annotationType();
            parameterTypes = INSN_MAPPINGS.get(annotationType);
        } else {
            annotationType = visitMethod.annotationType();
            parameterTypes = MAPPINGS.get(annotationType);
        }

        if (parameterTypes == null) {
            throw new PatchException(String.format(
                "Invalid annotation on %s.%s! Cannot find parameter types for %s",
                clazz.getName(),
                method.getName(),
                annotationType.getName()
            ));
        }

        if (!Arrays.equals(method.getParameterTypes(), parameterTypes) || method.getReturnType() != Void.TYPE) {
            throw new PatchException(String.format(
                "Invalid descriptor on %s.%s! Expected %s but found %s",
                clazz.getName(),
                method.getName(),
                Type.getMethodDescriptor(Type.VOID_TYPE, ASMUtils.getTypes(parameterTypes)),
                Type.getMethodDescriptor(method)
            ));
        }

        boolean enabled;
        if (config != null) {
            Setting setting = PatchUtils.getSetting(clazz, method);
            if (setting != null) {
                enabled = config.getBoolean(setting.value());
            } else {
                enabled = true;
                logger.debug("Missing setting on {}.{}", clazz.getName(), method.getName());
            }
        } else {
            enabled = true;
        }

        Clear clear = PatchUtils.getClear(method);

        method.setAccessible(true);
        MethodHandle methodHandle = LOOKUP.unreflect(method);
        return new PatchDescriptor(enabled, clazz, method, methodHandle, instance, visit, visitMethod, visitInsn,
            clear);
    }
}