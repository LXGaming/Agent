/*
 * Copyright 2023 Alex Thomson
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
import io.github.lxgaming.agent.asm.util.PatchUtils;
import io.github.lxgaming.agent.util.Constants;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;

public class PatchClassLoader extends ClassLoader {

    static {
        ClassLoader.registerAsParallelCapable();
    }

    protected final Logger logger;
    protected final ClassLoader platformClassLoader;
    protected final Set<String> transformerExclusions;
    protected final PatchTransformer transformer;

    public PatchClassLoader(PatchTransformer transformer) {
        this(getSystemClassLoader(), transformer);
    }

    public PatchClassLoader(@Nullable ClassLoader parent, PatchTransformer transformer) {
        super(parent);
        this.logger = LoggerFactory.getLogger(getClass());
        this.platformClassLoader = PatchUtils.getPlatformClassLoader();
        this.transformerExclusions = new HashSet<>();
        this.transformer = transformer;
    }

    public boolean addTransformerExclusion(String exclusion) {
        return transformerExclusions.add(exclusion);
    }

    public @Nullable Class<?> getLoadedClass(String name) {
        return findLoadedClass(name);
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (getClassLoadingLock(name)) {
            Class<?> c = findLoadedClass(name);
            if (c == null) {
                try {
                    c = platformClassLoader.loadClass(name);
                } catch (ClassNotFoundException ex) {
                    // no-op
                }
            }

            if (c == null) {
                if (canVisit(name)) {
                    String internalName = ASMUtils.getInternalName(name);
                    byte[] bytes = transform(internalName);
                    c = defineClass(name, bytes, 0, bytes.length);
                } else {
                    c = super.loadClass(name, resolve);
                }
            }

            if (resolve) {
                resolveClass(c);
            }

            return c;
        }
    }

    protected boolean canVisit(String name) {
        for (String exclusion : transformerExclusions) {
            if (ASMUtils.canVisitClass(name, exclusion)) {
                return false;
            }
        }

        return true;
    }

    protected byte[] transform(String name) throws ClassNotFoundException {
        byte[] bytes;
        try (InputStream inputStream = getResourceAsStream(ASMUtils.getResourceName(name))) {
            if (inputStream == null) {
                throw new IOException(String.format("Resource %s not found", name));
            }

            try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[Constants.IO.DEFAULT_BUFFER_SIZE];
                int read;
                while ((read = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, read);
                }

                bytes = outputStream.toByteArray();
            }
        } catch (IOException ex) {
            logger.error("Encountered an error while reading {}", name, ex);
            throw new ClassNotFoundException(name);
        }

        try {
            byte[] modifiedBytes = transformer.transform(this, name, bytes);
            if (modifiedBytes != null) {
                logger.debug("Transformed {}", name);
                return modifiedBytes;
            }
        } catch (Throwable t) {
            logger.error("Encountered an error while transforming {}", name, t);
        }

        return bytes;
    }
}