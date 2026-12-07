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

import io.github.lxgaming.agent.util.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Label;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

public class ASMUtils {

    // region Visits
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

        return methodDescriptor.equals(visitDescriptor); // Exact
    }

    public static boolean canVisit(@NotNull ClassNode classNode, int version, int access, @NotNull String name,
        @NotNull String signature, @NotNull String superName, @NotNull String[] interfaces) {
        return (version == -1 || version == classNode.version)
            && (access == -1 || (classNode.access & access) == access)
            && canVisitClass(classNode.name, name)
            && (signature.isEmpty() || signature.equals(classNode.signature))
            && canVisitClass(classNode.superName, superName)
            && (interfaces.length == 0 || StringUtils.containsAll(classNode.interfaces, interfaces));
    }

    public static boolean canVisit(@NotNull MethodNode methodNode, int access, @NotNull String name,
        @NotNull String descriptor, @NotNull String signature, @NotNull String[] exceptions) {
        return (access == -1 || (methodNode.access & access) == access)
            && (name.isEmpty() || name.equals(methodNode.name))
            && canVisitMethodDescriptor(methodNode.desc, descriptor)
            && (signature.isEmpty() || signature.equals(methodNode.signature))
            && (exceptions.length == 0 || StringUtils.containsAll(methodNode.exceptions, exceptions));
    }

    public static boolean canVisit(@NotNull AbstractInsnNode insnNode, int opcode) {
        return (opcode == -1 || opcode == insnNode.getOpcode());
    }

    public static boolean canVisit(@NotNull InsnNode insnNode, int opcode) {
        return canVisit((AbstractInsnNode) insnNode, opcode);
    }

    public static boolean canVisit(@NotNull TypeInsnNode insnNode, int opcode, @NotNull String type) {
        return canVisit(insnNode, opcode)
            && canVisitClass(insnNode.desc, type);
    }

    public static boolean canVisit(@NotNull FieldInsnNode insnNode, int opcode, @NotNull String owner,
        @NotNull String name, @NotNull String descriptor) {
        return canVisit(insnNode, opcode)
            && canVisitClass(insnNode.owner, owner)
            && (name.isEmpty() || name.equals(insnNode.name))
            && (descriptor.isEmpty() || descriptor.equals(insnNode.desc));
    }

    public static boolean canVisit(@NotNull MethodInsnNode insnNode, int opcode, @NotNull String owner,
        @NotNull String name, @NotNull String descriptor) {
        return canVisit(insnNode, opcode)
            && canVisitClass(insnNode.owner, owner)
            && (name.isEmpty() || name.equals(insnNode.name))
            && canVisitMethodDescriptor(insnNode.desc, descriptor);
    }
    // endregion

    // region MethodNode
    public static void clear(@NotNull MethodNode methodNode) {
        if (methodNode.instructions != null) methodNode.instructions.clear();
        if (methodNode.tryCatchBlocks != null) methodNode.tryCatchBlocks.clear();
        methodNode.maxStack = 0;
        methodNode.maxLocals = 0;
        if (methodNode.localVariables != null) methodNode.localVariables.clear();
        if (methodNode.visibleLocalVariableAnnotations != null) methodNode.visibleLocalVariableAnnotations.clear();
        if (methodNode.invisibleLocalVariableAnnotations != null) methodNode.invisibleLocalVariableAnnotations.clear();
    }
    // endregion

    // region LabelNode
    public static @NotNull LabelNode getLabelNode(@NotNull Label label) {
        if (!(label.info instanceof LabelNode)) {
            label.info = new LabelNode();
        }

        return (LabelNode) label.info;
    }
    // endregion

    // region InsnList
    public static void add(@NotNull InsnList insnList, @NotNull AbstractInsnNode... insnNodes) {
        for (AbstractInsnNode insnNode : insnNodes) {
            insnList.add(insnNode);
        }
    }

    public static void insert(@NotNull InsnList insnList, @Nullable AbstractInsnNode previousInsn,
        @NotNull AbstractInsnNode... insnNodes) {
        for (AbstractInsnNode insnNode : insnNodes) {
            if (previousInsn != null) {
                insnList.insert(previousInsn, insnNode);
            } else {
                insnList.insert(insnNode);
            }

            previousInsn = insnNode;
        }
    }

    public static void insertBefore(@NotNull InsnList insnList, @NotNull AbstractInsnNode nextInsn,
        @NotNull AbstractInsnNode... insnNodes) {
        for (AbstractInsnNode insnNode : insnNodes) {
            insnList.insertBefore(nextInsn, insnNode);
        }
    }
    // endregion

    // region Descriptors
    public static @NotNull String getInternalName(@NotNull String name) {
        return name.replace('.', '/');
    }

    public static @NotNull Type[] getTypes(@NotNull Class<?>... classes) {
        Type[] types = new Type[classes.length];
        for (int index = 0; index < classes.length; index++) {
            types[index] = Type.getType(classes[index]);
        }

        return types;
    }
    // endregion
}