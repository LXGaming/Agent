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
import io.github.lxgaming.agent.asm.model.PatchDescriptor;
import io.github.lxgaming.agent.asm.util.PatchUtils;
import io.github.lxgaming.agent.util.Constants;
import io.github.lxgaming.agent.util.PathUtils;
import io.github.lxgaming.agent.util.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;

public class PatchTransformer {

    protected final @NotNull Collection<PatchDescriptor> descriptors;
    protected final @NotNull Logger logger;
    protected @Nullable Config config;

    public PatchTransformer(@NotNull Collection<PatchDescriptor> descriptors, @Nullable Config config) {
        this(descriptors);
        this.config = config;
    }

    public PatchTransformer(@NotNull Collection<PatchDescriptor> descriptors) {
        this.descriptors = descriptors;
        this.logger = LoggerFactory.getLogger(getClass());
    }

    public byte[] transform(@NotNull ClassLoader classLoader, @NotNull String name, byte[] bytes) throws Throwable {
        ClassNode classNode = null;
        boolean cleared = false;
        boolean modified = false;
        for (PatchDescriptor descriptor : descriptors) {
            if (!descriptor.isEnabled()) {
                continue;
            }

            if (!PatchUtils.canVisit(name, descriptor.getVisit())) {
                continue;
            }

            if (classNode == null) {
                classNode = new ClassNode();
                ClassReader classReader = new ClassReader(bytes);
                classReader.accept(classNode, ClassReader.SKIP_DEBUG);
            }

            if (!PatchUtils.canVisit(classNode, descriptor.getVisit())) {
                continue;
            }

            for (MethodNode methodNode : classNode.methods) {
                if (!PatchUtils.canVisit(methodNode, descriptor.getVisitMethod())) {
                    continue;
                }

                if (descriptor.getVisitInsn() == null) {
                    if (!cleared && descriptor.getClear() != null) {
                        PatchUtils.clear(methodNode, descriptor.getClear());
                        cleared = true;
                    }

                    PatchUtils.invoke(descriptor, classNode, methodNode);
                    modified = true;
                    continue;
                }

                for (AbstractInsnNode insnNode : methodNode.instructions) {
                    if (!PatchUtils.canVisit(insnNode, descriptor.getVisitInsn())) {
                        continue;
                    }

                    if (!cleared && descriptor.getClear() != null) {
                        PatchUtils.clear(methodNode, descriptor.getClear());
                        cleared = true;
                    }

                    PatchUtils.invoke(descriptor, classNode, methodNode, insnNode);
                    modified = true;

                    if (cleared) {
                        break;
                    }
                }
            }
        }

        if (classNode == null || !modified) {
            return null;
        }

        ClassWriter classWriter = new ClassWriterImpl(ClassWriter.COMPUTE_FRAMES, classLoader, classNode);
        classNode.accept(classWriter);

        byte[] modifiedBytes = classWriter.toByteArray();
        export(name, modifiedBytes);
        return modifiedBytes;
    }

    protected void export(@NotNull String name, byte[] bytes) {
        if (config == null || !config.getBoolean(Constants.Configuration.DEBUG_EXPORT)) {
            return;
        }

        String exportDir = config.getString(Constants.Configuration.DEBUG_EXPORT_DIR);
        if (StringUtils.isBlank(exportDir)) {
            return;
        }

        try {
            Path path = PathUtils.getWorkingDirectory().resolve(exportDir).resolve(name + ".class");
            Path parentPath = path.getParent();
            if (parentPath != null && !Files.exists(parentPath)) {
                Files.createDirectories(parentPath);
            }

            Files.write(path, bytes);
            logger.info("Exported {}", path);
        } catch (IOException ex) {
            logger.error("Encountered an error while exporting {}", name, ex);
        }
    }
}