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

import io.github.lxgaming.agent.asm.util.ASMUtils;
import io.github.lxgaming.agent.util.Constants;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class PatchClassWriter extends ClassWriter {

    protected static final Map<String, String> CLASS_PARENTS = new ConcurrentHashMap<>();
    protected static final Map<String, Set<String>> CLASS_HIERARCHIES = new ConcurrentHashMap<>();
    protected static final Map<String, Boolean> IS_INTERFACE = new ConcurrentHashMap<>();

    protected final ClassLoader classLoader;
    protected final ClassNode classNode;
    protected boolean computed;

    public PatchClassWriter(int flags, ClassLoader classLoader, ClassNode classNode) {
        super(flags);
        this.classLoader = classLoader;
        this.classNode = classNode;
    }

    @Override
    protected String getCommonSuperClass(String left, String right) {
        if (!computed) {
            computeHierarchy(classNode);
            this.computed = true;
        }

        if (getSupers(right).contains(left)) {
            return left;
        }

        if (getSupers(left).contains(right)) {
            return right;
        }

        if (isInterface(left) || isInterface(right)) {
            return Constants.Classes.OBJECT;
        }

        String name = left;
        do {
            name = getSuper(name);
        } while (!getSupers(right).contains(name));

        return name;
    }

    @Override
    protected ClassLoader getClassLoader() {
        return classLoader;
    }

    protected String getSuper(String name) {
        computeHierarchy(name);
        return Objects.requireNonNull(CLASS_PARENTS.get(name));
    }

    protected Set<String> getSupers(String name) {
        computeHierarchy(name);
        return Objects.requireNonNull(CLASS_HIERARCHIES.get(name));
    }

    protected boolean isInterface(String name) {
        return Objects.requireNonNull(IS_INTERFACE.get(name));
    }

    protected void computeHierarchy(ClassNode classNode) {
        if (CLASS_HIERARCHIES.containsKey(classNode.name)) {
            return;
        }

        computeHierarchy(classNode.access, classNode.name, classNode.superName, classNode.interfaces);
    }

    protected void computeHierarchy(String name) {
        if (CLASS_HIERARCHIES.containsKey(name)) {
            return;
        }

        Class<?> clazz;
        if (classLoader instanceof PatchClassLoader) {
            clazz = ((PatchClassLoader) classLoader).getLoadedClass(ASMUtils.getExternalName(name));
        } else {
            clazz = null;
        }

        if (clazz != null) {
            computeHierarchy(name, clazz);
        } else {
            ClassReader classReader;
            try (InputStream inputStream = getResourceAsStream(ASMUtils.getResourceName(name))) {
                classReader = new ClassReader(inputStream);
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }

            computeHierarchy(classReader.getAccess(), classReader.getClassName(), classReader.getSuperName(),
                Arrays.asList(classReader.getInterfaces()));
        }
    }

    protected void computeHierarchy(String name, Class<?> clazz) {
        Set<String> hierarchies = new HashSet<>();
        Class<?> superClass = clazz.getSuperclass();
        if (superClass != null) {
            String superName = ASMUtils.getInternalName(superClass.getName());
            CLASS_PARENTS.put(name, superName);
            if (!CLASS_HIERARCHIES.containsKey(superName)) {
                computeHierarchy(superName, superClass);
            }

            hierarchies.add(name);
            hierarchies.addAll(CLASS_HIERARCHIES.get(superName));
        } else {
            hierarchies.add(Constants.Classes.OBJECT);
        }

        IS_INTERFACE.put(name, clazz.isInterface());
        for (Class<?> interfaceClass : clazz.getInterfaces()) {
            String interfaceName = ASMUtils.getInternalName(interfaceClass.getName());
            if (!CLASS_HIERARCHIES.containsKey(interfaceName)) {
                computeHierarchy(interfaceName, interfaceClass);
            }

            hierarchies.add(interfaceName);
            hierarchies.addAll(CLASS_HIERARCHIES.get(interfaceName));
        }

        CLASS_HIERARCHIES.put(name, hierarchies);
    }

    protected void computeHierarchy(int access, String name, @Nullable String superName, Iterable<String> interfaces) {
        Set<String> hierarchies = new HashSet<>();
        if (superName != null) {
            CLASS_PARENTS.put(name, superName);
            computeHierarchy(superName);
            hierarchies.add(name);
            hierarchies.addAll(CLASS_HIERARCHIES.get(superName));
        } else {
            hierarchies.add(Constants.Classes.OBJECT);
        }

        IS_INTERFACE.put(name, (access & Opcodes.ACC_INTERFACE) != 0);
        for (String interfaceName : interfaces) {
            computeHierarchy(interfaceName);
            hierarchies.add(interfaceName);
            hierarchies.addAll(CLASS_HIERARCHIES.get(interfaceName));
        }

        CLASS_HIERARCHIES.put(name, hierarchies);
    }

    protected InputStream getResourceAsStream(String name) throws IOException {
        InputStream resource = getClassLoader().getResourceAsStream(name);
        if (resource != null) {
            return resource;
        }

        InputStream systemResource = ClassLoader.getSystemResourceAsStream(name);
        if (systemResource != null) {
            return systemResource;
        }

        throw new IOException(String.format("Resource %s not found", name));
    }
}