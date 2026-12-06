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
import io.github.lxgaming.agent.util.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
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

    public static boolean canVisit(@NotNull String className, @NotNull Visit visit) {
        return canVisitClass(className, visit.name());
    }

    public static boolean canVisit(@NotNull ClassNode classNode, @NotNull Visit visit) {
        return (visit.version() == -1 || visit.version() == classNode.version)
            && (visit.access() == -1 || (classNode.access & visit.access()) == visit.access())
            && canVisitClass(classNode.name, visit.name())
            && (visit.signature().isEmpty() || visit.signature().equals(classNode.signature))
            && canVisitClass(classNode.superName, visit.superName())
            && (visit.interfaces().length == 0 || StringUtils.containsAll(classNode.interfaces, visit.interfaces()));
    }

    public static boolean canVisit(@NotNull MethodNode methodNode, @NotNull VisitMethod visitMethod) {
        return (visitMethod.access() == -1 || (methodNode.access & visitMethod.access()) == visitMethod.access())
            && (visitMethod.name().isEmpty() || visitMethod.name().equals(methodNode.name))
            && canVisitMethodDescriptor(methodNode.desc, visitMethod.descriptor())
            && (visitMethod.signature().isEmpty() || visitMethod.signature().equals(methodNode.signature))
            && (visitMethod.exceptions().length == 0 || StringUtils.containsAll(methodNode.exceptions, visitMethod.exceptions()));
    }

    public static boolean canVisit(@NotNull AbstractInsnNode abstractInsnNode, @NotNull Annotation annotation) {
        if (annotation instanceof VisitMethodInsn && abstractInsnNode instanceof MethodInsnNode) {
            VisitMethodInsn visitInsn = (VisitMethodInsn) annotation;
            MethodInsnNode insnNode = (MethodInsnNode) abstractInsnNode;
            return (visitInsn.opcode() == -1 || visitInsn.opcode() == insnNode.getOpcode())
                && canVisitClass(insnNode.owner, visitInsn.owner())
                && (visitInsn.name().isEmpty() || visitInsn.name().equals(insnNode.name))
                && canVisitMethodDescriptor(insnNode.desc, visitInsn.descriptor());
        }

        if (annotation instanceof VisitFieldInsn && abstractInsnNode instanceof FieldInsnNode) {
            VisitFieldInsn visitInsn = (VisitFieldInsn) annotation;
            FieldInsnNode insnNode = (FieldInsnNode) abstractInsnNode;
            return (visitInsn.opcode() == -1 || visitInsn.opcode() == insnNode.getOpcode())
                && canVisitClass(insnNode.owner, visitInsn.owner())
                && (visitInsn.name().isEmpty() || visitInsn.name().equals(insnNode.name))
                && (visitInsn.descriptor().isEmpty() || visitInsn.descriptor().equals(insnNode.desc));
        }

        if (annotation instanceof VisitTypeInsn && abstractInsnNode instanceof TypeInsnNode) {
            VisitTypeInsn visitInsn = (VisitTypeInsn) annotation;
            TypeInsnNode insnNode = (TypeInsnNode) abstractInsnNode;
            return (visitInsn.opcode() == -1 || visitInsn.opcode() == insnNode.getOpcode())
                && canVisitClass(insnNode.desc, visitInsn.type());
        }

        if (annotation instanceof VisitInsn && abstractInsnNode instanceof InsnNode) {
            VisitInsn visitInsn = (VisitInsn) annotation;
            InsnNode insnNode = (InsnNode) abstractInsnNode;
            return (visitInsn.opcode() == -1 || visitInsn.opcode() == insnNode.getOpcode());
        }

        if (annotation instanceof VisitAbstractInsn) {
            VisitAbstractInsn visitInsn = (VisitAbstractInsn) annotation;
            return (visitInsn.opcode() == -1 || visitInsn.opcode() == abstractInsnNode.getOpcode());
        }

        return false;
    }

    public static boolean canVisitClass(@NotNull String className, @NotNull String visitName) {
        if (visitName.isEmpty()) {
            return true;
        }

        return visitName.charAt(visitName.length() - 1) == '/'
            ? className.startsWith(visitName) // Package
            : className.equals(visitName); // Class
    }

    public static boolean canVisitMethodDescriptor(@NotNull String methodDescriptor, @NotNull String visitDescriptor) {
        if (visitDescriptor.isEmpty()) {
            return true;
        }

        int startIndex = visitDescriptor.indexOf('(');
        int endIndex = visitDescriptor.indexOf(')');
        if (startIndex == -1 && endIndex == -1) {
            return methodDescriptor.endsWith(visitDescriptor); // Return Type
        }

        if (startIndex == 0 && endIndex == visitDescriptor.length() - 1) {
            return methodDescriptor.startsWith(visitDescriptor); // Parameters
        }

        return methodDescriptor.equals(visitDescriptor);
    }

    public static void clear(@NotNull MethodNode methodNode, @NotNull Clear clear) {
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

    public static @Nullable Clear getClear(@NotNull AnnotatedElement element) {
        return element.getDeclaredAnnotation(Clear.class);
    }

    public static @Nullable Setting getSetting(@NotNull AnnotatedElement element) {
        return element.getDeclaredAnnotation(Setting.class);
    }

    public static @Nullable Setting getSetting(@NotNull Class<?> clazz, @NotNull Method method) {
        Setting methodSetting = getSetting(method);
        if (methodSetting != null) {
            return methodSetting;
        }

        return getSetting(clazz);
    }

    public static @Nullable Setting getSetting(@NotNull PatchDescriptor descriptor) {
        return getSetting(descriptor.getClazz(), descriptor.getMethod());
    }

    public static void invoke(@NotNull PatchDescriptor descriptor, @NotNull ClassNode classNode,
        @NotNull MethodNode methodNode) throws Throwable {
        if (Modifier.isStatic(descriptor.getMethod().getModifiers())) {
            descriptor.getMethodHandle().invoke(classNode, methodNode);
        } else {
            descriptor.getMethodHandle().invoke(descriptor.getInstance(), classNode, methodNode);
        }
    }

    public static void invoke(@NotNull PatchDescriptor descriptor, @NotNull ClassNode classNode,
        @NotNull MethodNode methodNode, @NotNull AbstractInsnNode insnNode) throws Throwable {
        if (Modifier.isStatic(descriptor.getMethod().getModifiers())) {
            descriptor.getMethodHandle().invoke(classNode, methodNode, insnNode);
        } else {
            descriptor.getMethodHandle().invoke(descriptor.getInstance(), classNode, methodNode, insnNode);
        }
    }

    public static boolean isAssignable(Class<?> left, Class<?> right) {
        return left == right
            || left.isPrimitive() && isAssignablePrimitive(left, right)
            || right.isPrimitive() && isAssignablePrimitive(right, left)
            || left.isAssignableFrom(right);
    }

    public static boolean isAssignablePrimitive(Class<?> left, Class<?> right) {
        return left == boolean.class && right == Boolean.class
            || left == char.class && right == Character.class
            || left == byte.class && right == Byte.class
            || left == short.class && right == Short.class
            || left == int.class && right == Integer.class
            || left == long.class && right == Long.class
            || left == float.class && right == Float.class
            || left == double.class && right == Double.class
            || left == void.class && right == Void.class;
    }
}