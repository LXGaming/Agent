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
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Label;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class ASMUtils {

    // region Visits
    public static boolean canVisitClass(String className, String visitName) {
        if (visitName.isEmpty()) {
            return true;
        }

        char character = visitName.charAt(visitName.length() - 1);
        return character == '/' || character == '.'
            ? className.startsWith(visitName) // Package
            : className.equals(visitName); // Class
    }

    public static boolean canVisitMethodDescriptor(String methodDescriptor, String visitDescriptor) {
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

    public static boolean canVisit(ClassNode classNode, int version, int access, String name, String signature,
        String superName, String[] interfaces) {
        return (version == -1 || version == classNode.version)
            && (access == -1 || (classNode.access & access) == access)
            && canVisitClass(classNode.name, name)
            && (signature.isEmpty() || signature.equals(classNode.signature))
            && canVisitClass(classNode.superName, superName)
            && (interfaces.length == 0 || StringUtils.containsAll(classNode.interfaces, interfaces));
    }

    public static boolean canVisit(FieldNode fieldNode, int access, String name, String descriptor, String signature) {
        return (access == -1 || (fieldNode.access & access) == access)
            && (name.isEmpty() || name.equals(fieldNode.name))
            && (descriptor.isEmpty() || descriptor.equals(fieldNode.desc))
            && (signature.isEmpty() || signature.equals(fieldNode.signature));
    }

    public static boolean canVisit(MethodNode methodNode, int access, String name, String descriptor, String signature,
        String[] exceptions) {
        return (access == -1 || (methodNode.access & access) == access)
            && (name.isEmpty() || name.equals(methodNode.name))
            && canVisitMethodDescriptor(methodNode.desc, descriptor)
            && (signature.isEmpty() || signature.equals(methodNode.signature))
            && (exceptions.length == 0 || StringUtils.containsAll(methodNode.exceptions, exceptions));
    }

    public static boolean canVisit(AbstractInsnNode insnNode, int opcode) {
        return (opcode == -1 || opcode == insnNode.getOpcode());
    }

    public static boolean canVisit(InsnNode insnNode, int opcode) {
        return canVisit((AbstractInsnNode) insnNode, opcode);
    }

    public static boolean canVisit(TypeInsnNode insnNode, int opcode, String type) {
        return canVisit(insnNode, opcode)
            && canVisitClass(insnNode.desc, type);
    }

    public static boolean canVisit(FieldInsnNode insnNode, int opcode, String owner, String name, String descriptor) {
        return canVisit(insnNode, opcode)
            && canVisitClass(insnNode.owner, owner)
            && (name.isEmpty() || name.equals(insnNode.name))
            && (descriptor.isEmpty() || descriptor.equals(insnNode.desc));
    }

    public static boolean canVisit(MethodInsnNode insnNode, int opcode, String owner, String name, String descriptor) {
        return canVisit(insnNode, opcode)
            && canVisitClass(insnNode.owner, owner)
            && (name.isEmpty() || name.equals(insnNode.name))
            && canVisitMethodDescriptor(insnNode.desc, descriptor);
    }
    // endregion

    // region ClassNode
    public static boolean addField(ClassNode classNode, FieldNode fieldNode) {
        for (FieldNode field : classNode.fields) {
            if (field.name.equals(fieldNode.name) && field.desc.equals(fieldNode.desc)) {
                return false;
            }
        }

        return classNode.fields.add(fieldNode);
    }

    public static boolean addMethod(ClassNode classNode, MethodNode methodNode) {
        for (MethodNode method : classNode.methods) {
            if (method.name.equals(methodNode.name) && method.desc.equals(methodNode.desc)) {
                return false;
            }
        }

        return classNode.methods.add(methodNode);
    }

    public static List<FieldNode> findFieldNodes(ClassNode classNode, int access, String name, String descriptor,
        String signature) {
        List<FieldNode> fieldNodes = new ArrayList<>();
        for (FieldNode fieldNode : classNode.fields) {
            if (canVisit(fieldNode, access, name, descriptor, signature)) {
                fieldNodes.add(fieldNode);
            }
        }

        return fieldNodes;
    }

    public static List<MethodNode> findMethodNodes(ClassNode classNode, int access, String name, String descriptor,
        String signature, String[] exceptions) {
        List<MethodNode> methodNodes = new ArrayList<>();
        for (MethodNode methodNode : classNode.methods) {
            if (canVisit(methodNode, access, name, descriptor, signature, exceptions)) {
                methodNodes.add(methodNode);
            }
        }

        return methodNodes;
    }
    // endregion

    // region MethodNode
    public static int addArgument(MethodNode methodNode, String descriptor, String signature) {
        Type returnType = Type.getReturnType(methodNode.desc);
        Type[] argumentTypes = Type.getArgumentTypes(methodNode.desc);
        Type[] newArgumentTypes = new Type[argumentTypes.length + 1];
        System.arraycopy(argumentTypes, 0, newArgumentTypes, 0, argumentTypes.length);

        int argumentIndex = newArgumentTypes.length - 1;
        newArgumentTypes[argumentIndex] = Type.getType(descriptor);
        methodNode.desc = Type.getMethodDescriptor(returnType, newArgumentTypes);

        if (!signature.isEmpty()) {
            StringBuilder signatureBuilder;
            if (methodNode.signature != null) {
                signatureBuilder = new StringBuilder(methodNode.signature);
            } else {
                signatureBuilder = new StringBuilder("()");
                signatureBuilder.append(returnType.getDescriptor());
            }

            int endIndex = signatureBuilder.lastIndexOf(")");
            signatureBuilder.insert(endIndex, signature);
            methodNode.signature = signatureBuilder.toString();
        }

        return ((methodNode.access & Opcodes.ACC_STATIC) != 0 ? 0 : 1) + argumentIndex;
    }

    public static void clear(MethodNode methodNode) {
        if (methodNode.instructions != null) methodNode.instructions.clear();
        if (methodNode.tryCatchBlocks != null) methodNode.tryCatchBlocks.clear();
        methodNode.maxStack = 0;
        methodNode.maxLocals = 0;
        if (methodNode.localVariables != null) methodNode.localVariables.clear();
        if (methodNode.visibleLocalVariableAnnotations != null) methodNode.visibleLocalVariableAnnotations.clear();
        if (methodNode.invisibleLocalVariableAnnotations != null) methodNode.invisibleLocalVariableAnnotations.clear();
    }

    public static List<FieldInsnNode> findFieldInsnNodes(MethodNode methodNode, int opcode, String owner, String name,
        String descriptor) {
        List<FieldInsnNode> insnNodes = new ArrayList<>();
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions) {
            if (!(abstractInsnNode instanceof FieldInsnNode)) {
                continue;
            }

            FieldInsnNode insnNode = (FieldInsnNode) abstractInsnNode;
            if (canVisit(insnNode, opcode, owner, name, descriptor)) {
                insnNodes.add(insnNode);
            }
        }

        return insnNodes;
    }

    public static List<MethodInsnNode> findMethodInsnNodes(MethodNode methodNode, int opcode, String owner, String name,
        String descriptor) {
        List<MethodInsnNode> insnNodes = new ArrayList<>();
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions) {
            if (!(abstractInsnNode instanceof MethodInsnNode)) {
                continue;
            }

            MethodInsnNode insnNode = (MethodInsnNode) abstractInsnNode;
            if (canVisit(insnNode, opcode, owner, name, descriptor)) {
                insnNodes.add(insnNode);
            }
        }

        return insnNodes;
    }

    public static int getNextArgumentIndex(MethodNode methodNode) {
        int nextIndex = (methodNode.access & Opcodes.ACC_STATIC) != 0 ? 0 : 1;
        for (Type argumentType : Type.getArgumentTypes(methodNode.desc)) {
            nextIndex += argumentType.getSize();
        }

        return nextIndex;
    }

    public static int getNextVariableIndex(MethodNode methodNode) {
        int nextIndex = getNextArgumentIndex(methodNode);
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions) {
            if (abstractInsnNode instanceof VarInsnNode) {
                VarInsnNode insnNode = (VarInsnNode) abstractInsnNode;
                int opcode = insnNode.getOpcode();
                boolean wide = opcode == Opcodes.LLOAD
                    || opcode == Opcodes.DLOAD
                    || opcode == Opcodes.LSTORE
                    || opcode == Opcodes.DSTORE;
                nextIndex = Math.max(nextIndex, insnNode.var + (wide ? 2 : 1));
            } else if (abstractInsnNode instanceof IincInsnNode) {
                IincInsnNode insnNode = (IincInsnNode) abstractInsnNode;
                nextIndex = Math.max(nextIndex, insnNode.var + 1);
            }
        }

        return Math.max(nextIndex, methodNode.maxLocals);
    }
    // endregion

    // region LabelNode
    public static Label getLabel(LabelNode labelNode) {
        Label label = labelNode.getLabel();
        if (!Objects.equals(label.info, labelNode)) {
            label.info = labelNode;
        }

        return label;
    }

    public static LabelNode getLabelNode(Label label) {
        if (!(label.info instanceof LabelNode)) {
            label.info = new LabelNode();
        }

        return (LabelNode) label.info;
    }
    // endregion

    // region InsnList
    public static void add(InsnList insnList, AbstractInsnNode... insnNodes) {
        for (AbstractInsnNode insnNode : insnNodes) {
            insnList.add(insnNode);
        }
    }

    public static void insert(InsnList insnList, @Nullable AbstractInsnNode previousInsn,
        AbstractInsnNode... insnNodes) {
        for (AbstractInsnNode insnNode : insnNodes) {
            if (previousInsn != null) {
                insnList.insert(previousInsn, insnNode);
            } else {
                insnList.insert(insnNode);
            }

            previousInsn = insnNode;
        }
    }

    public static void insertBefore(InsnList insnList, AbstractInsnNode nextInsn, AbstractInsnNode... insnNodes) {
        for (AbstractInsnNode insnNode : insnNodes) {
            insnList.insertBefore(nextInsn, insnNode);
        }
    }
    // endregion

    // region Descriptors
    public static String getExternalName(String name) {
        return name.replace('/', '.');
    }

    public static String getInternalName(String name) {
        return name.replace('.', '/');
    }

    public static String getResourceName(String name) {
        return name + ".class";
    }

    public static Type[] getTypes(Class<?>... classes) {
        Type[] types = new Type[classes.length];
        for (int index = 0; index < classes.length; index++) {
            types[index] = Type.getType(classes[index]);
        }

        return types;
    }
    // endregion

    // region Instructions
    public static void printStackTrace(MethodNode methodNode) {
        printStackTrace(methodNode, null);
    }

    public static void printStackTrace(MethodNode methodNode, @Nullable String message) {
        insert(methodNode.instructions, null,
            // region new Exception(message).printStackTrace();
            new TypeInsnNode(Opcodes.NEW, "java/lang/Exception"),
            new InsnNode(Opcodes.DUP),
            message != null
                ? new LdcInsnNode(message)
                : new InsnNode(Opcodes.ACONST_NULL),
            new MethodInsnNode(
                Opcodes.INVOKESPECIAL,
                "java/lang/Exception",
                "<init>",
                "(Ljava/lang/String;)V",
                false
            ),
            new MethodInsnNode(
                Opcodes.INVOKEVIRTUAL,
                "java/lang/Exception",
                "printStackTrace",
                "()V",
                false
            )
            // endregion
        );
    }
    // endregion
}