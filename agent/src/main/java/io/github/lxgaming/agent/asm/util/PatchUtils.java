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

package io.github.lxgaming.agent.asm.util;

import io.github.lxgaming.agent.asm.annotation.Clear;
import io.github.lxgaming.agent.asm.annotation.Setting;
import io.github.lxgaming.agent.asm.annotation.Visit;
import io.github.lxgaming.agent.asm.annotation.VisitAbstractInsn;
import io.github.lxgaming.agent.asm.annotation.VisitFieldInsn;
import io.github.lxgaming.agent.asm.annotation.VisitInsn;
import io.github.lxgaming.agent.asm.annotation.VisitMethod;
import io.github.lxgaming.agent.asm.annotation.VisitMethodInsn;
import io.github.lxgaming.agent.asm.annotation.VisitTypeInsn;
import io.github.lxgaming.agent.asm.model.PatchDescriptor;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public class PatchUtils {

    // Annotations
    public static boolean canVisit(String className, Visit visit) {
        return ASMUtils.canVisitClass(className, visit.name());
    }

    public static boolean canVisit(ClassNode classNode, Visit visit) {
        return ASMUtils.canVisit(classNode, visit.version(), visit.access(), visit.name(), visit.signature(),
            visit.superName(), visit.interfaces());
    }

    public static boolean canVisit(MethodNode methodNode, VisitMethod visitMethod) {
        return ASMUtils.canVisit(methodNode, visitMethod.access(), visitMethod.name(), visitMethod.descriptor(),
            visitMethod.signature(), visitMethod.exceptions());
    }

    public static boolean canVisit(AbstractInsnNode abstractInsnNode, Annotation annotation) {
        if (annotation instanceof VisitMethodInsn && abstractInsnNode instanceof MethodInsnNode) {
            VisitMethodInsn visitInsn = (VisitMethodInsn) annotation;
            MethodInsnNode insnNode = (MethodInsnNode) abstractInsnNode;
            return ASMUtils.canVisit(insnNode, visitInsn.opcode(), visitInsn.owner(), visitInsn.name(),
                visitInsn.descriptor());
        }

        if (annotation instanceof VisitFieldInsn && abstractInsnNode instanceof FieldInsnNode) {
            VisitFieldInsn visitInsn = (VisitFieldInsn) annotation;
            FieldInsnNode insnNode = (FieldInsnNode) abstractInsnNode;
            return ASMUtils.canVisit(insnNode, visitInsn.opcode(), visitInsn.owner(), visitInsn.name(),
                visitInsn.descriptor());
        }

        if (annotation instanceof VisitTypeInsn && abstractInsnNode instanceof TypeInsnNode) {
            VisitTypeInsn visitInsn = (VisitTypeInsn) annotation;
            TypeInsnNode insnNode = (TypeInsnNode) abstractInsnNode;
            return ASMUtils.canVisit(insnNode, visitInsn.opcode(), visitInsn.type());
        }

        if (annotation instanceof VisitInsn && abstractInsnNode instanceof InsnNode) {
            VisitInsn visitInsn = (VisitInsn) annotation;
            InsnNode insnNode = (InsnNode) abstractInsnNode;
            return ASMUtils.canVisit(insnNode, visitInsn.opcode());
        }

        if (annotation instanceof VisitAbstractInsn) {
            VisitAbstractInsn visitInsn = (VisitAbstractInsn) annotation;
            return ASMUtils.canVisit(abstractInsnNode, visitInsn.opcode());
        }

        return false;
    }

    public static void clear(MethodNode methodNode, Clear clear) {
        if (clear.instructions() && methodNode.instructions != null) methodNode.instructions.clear();
        if (clear.tryCatchBlocks() && methodNode.tryCatchBlocks != null) methodNode.tryCatchBlocks.clear();
        if (clear.maxStack()) methodNode.maxStack = 0;
        if (clear.maxLocals()) methodNode.maxLocals = 0;
        if (clear.localVariables() && methodNode.localVariables != null) methodNode.localVariables.clear();
        if (clear.visibleLocalVariableAnnotations() && methodNode.visibleLocalVariableAnnotations != null)
            methodNode.visibleLocalVariableAnnotations.clear();
        if (clear.invisibleLocalVariableAnnotations() && methodNode.invisibleLocalVariableAnnotations != null)
            methodNode.invisibleLocalVariableAnnotations.clear();
    }

    public static @Nullable Clear getClear(AnnotatedElement element) {
        return element.getDeclaredAnnotation(Clear.class);
    }

    public static @Nullable Setting getSetting(AnnotatedElement element) {
        return element.getDeclaredAnnotation(Setting.class);
    }

    public static @Nullable Setting getSetting(Class<?> clazz, Method method) {
        Setting methodSetting = getSetting(method);
        if (methodSetting != null) {
            return methodSetting;
        }

        return getSetting(clazz);
    }

    public static @Nullable Setting getSetting(PatchDescriptor descriptor) {
        return getSetting(descriptor.getClazz(), descriptor.getMethod());
    }
    // endregion

    // region Reflection
    public static ClassLoader getPlatformClassLoader() {
        ClassLoader classLoader = ClassLoader.getSystemClassLoader();
        if (classLoader.getParent() != null) {
            return classLoader.getParent();
        }

        return classLoader;
    }

    public static @Nullable Object invoke(PatchDescriptor descriptor, ClassNode classNode, MethodNode methodNode)
        throws Throwable {
        if (Modifier.isStatic(descriptor.getMethod().getModifiers())) {
            return descriptor.getMethodHandle().invoke(classNode, methodNode);
        } else {
            return descriptor.getMethodHandle().invoke(descriptor.getInstance(), classNode, methodNode);
        }
    }

    public static @Nullable Object invoke(PatchDescriptor descriptor, ClassNode classNode, MethodNode methodNode,
        AbstractInsnNode insnNode) throws Throwable {
        if (Modifier.isStatic(descriptor.getMethod().getModifiers())) {
            return descriptor.getMethodHandle().invoke(classNode, methodNode, insnNode);
        } else {
            return descriptor.getMethodHandle().invoke(descriptor.getInstance(), classNode, methodNode, insnNode);
        }
    }

    public static boolean isAssignable(Class<?> left, Class<?> right) {
        return left == right
            || (left.isPrimitive() && isAssignablePrimitive(left, right))
            || (right.isPrimitive() && isAssignablePrimitive(right, left))
            || left.isAssignableFrom(right);
    }

    public static boolean isAssignablePrimitive(Class<?> left, Class<?> right) {
        return (left == boolean.class && right == Boolean.class)
            || (left == char.class && right == Character.class)
            || (left == byte.class && right == Byte.class)
            || (left == short.class && right == Short.class)
            || (left == int.class && right == Integer.class)
            || (left == long.class && right == Long.class)
            || (left == float.class && right == Float.class)
            || (left == double.class && right == Double.class)
            || (left == void.class && right == Void.class);
    }
    // endregion
}