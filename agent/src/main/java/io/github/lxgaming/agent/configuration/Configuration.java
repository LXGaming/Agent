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

package io.github.lxgaming.agent.configuration;

import com.typesafe.config.Config;
import com.typesafe.config.ConfigException;
import com.typesafe.config.ConfigFactory;
import com.typesafe.config.ConfigParseOptions;
import com.typesafe.config.ConfigRenderOptions;
import com.typesafe.config.ConfigResolveOptions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class Configuration {

    protected static final @NotNull ConfigParseOptions DEFAULT_PARSE_OPTIONS = ConfigParseOptions.defaults();
    protected static final @NotNull ConfigRenderOptions DEFAULT_RENDER_OPTIONS = ConfigRenderOptions.defaults()
        .setOriginComments(false)
        .setJson(false);
    protected static final @NotNull ConfigResolveOptions DEFAULT_RESOLVE_OPTIONS = ConfigResolveOptions.defaults();

    protected final @NotNull Path path;
    protected @Nullable Config config;
    protected @Nullable Config overrideConfig;

    public Configuration(@NotNull Path path) {
        this.path = path;
    }

    public synchronized void load() throws IOException {
        Config externalConfig;
        try {
            externalConfig = ConfigFactory.parseFile(path.toFile(), DEFAULT_PARSE_OPTIONS);
        } catch (ConfigException ex) {
            throw new IOException("Failed to parse external config", ex);
        }

        Config internalConfig;
        try {
            internalConfig = ConfigFactory.parseResources(path.getFileName().toString(), DEFAULT_PARSE_OPTIONS);
        } catch (ConfigException ex) {
            throw new IOException("Failed to parse internal config", ex);
        }

        Config config = externalConfig.withFallback(internalConfig);
        this.overrideConfig = ConfigFactory.defaultOverrides().withFallback(config).resolve(DEFAULT_RESOLVE_OPTIONS);
        this.config = config.resolveWith(overrideConfig, DEFAULT_RESOLVE_OPTIONS);
    }

    public synchronized void save() throws IOException {
        if (config == null) {
            throw new IllegalStateException("Config is null");
        }

        Path parentPath = path.getParent();
        if (parentPath != null && !Files.exists(parentPath)) {
            Files.createDirectories(parentPath);
        }

        String value = config.root().render(DEFAULT_RENDER_OPTIONS);
        Files.write(path, value.getBytes(StandardCharsets.UTF_8));
    }

    public @NotNull Config get() {
        if (config == null) {
            throw new IllegalStateException("Config is null");
        }

        return config;
    }

    public @NotNull Config getOverride() {
        if (overrideConfig == null) {
            throw new IllegalStateException("Override Config is null");
        }

        return overrideConfig;
    }
}