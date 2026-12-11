/*
 * Copyright 2026 Alex Thomson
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

package io.github.lxgaming.agent.util;

import org.jetbrains.annotations.NotNull;

public final class Constants {

    private Constants() {
    }

    public static final class Classes {

        public static final @NotNull String OBJECT = "java/lang/Object";

        private Classes() {
        }
    }

    public static final class Configuration {

        public static final @NotNull String DEBUG_EXPORT = "debug.export";
        public static final @NotNull String DEBUG_EXPORT_DIR = "debug.export-dir";
        public static final @NotNull String DEBUG_LOG_FILE = "debug.log-file";
        public static final @NotNull String DEBUG_LOG_LEVEL = "debug.log-level";

        private Configuration() {
        }
    }

    public static final class IO {

        public static final int DEFAULT_BUFFER_SIZE = 8192;

        private IO() {
        }
    }
}