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

package io.github.lxgaming.agent;

import io.github.lxgaming.agent.api.AgentService;
import io.github.lxgaming.agent.asm.PatchCollection;
import io.github.lxgaming.agent.configuration.Configuration;
import io.github.lxgaming.agent.util.Constants;
import io.github.lxgaming.agent.util.PathUtils;
import io.github.lxgaming.agent.util.StringUtils;

import java.io.IOException;
import java.lang.instrument.Instrumentation;
import java.nio.file.Path;
import java.util.ServiceLoader;

public class Main {

    private static final ServiceLoader<AgentService> AGENT_SERVICES = ServiceLoader.load(AgentService.class);

    public static void premain(String agentArgs, Instrumentation inst) throws IOException {
        Path workingDirectory = PathUtils.getWorkingDirectory();
        Path configPath = workingDirectory.resolve("agent.conf");

        Configuration configuration = new Configuration(configPath);
        configuration.load();
        configuration.save();

        String logFile = configuration.getOverride().getString(Constants.Configuration.DEBUG_LOG_FILE);
        if (StringUtils.isNotBlank(logFile)) {
            Path logPath = workingDirectory.resolve(logFile);
            System.setProperty("org.slf4j.simpleLogger.logFile", logPath.toString());
        }

        String logLevel = configuration.getOverride().getString(Constants.Configuration.DEBUG_LOG_LEVEL);
        if (StringUtils.isNotBlank(logLevel)) {
            System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", logLevel);
        }

        PatchCollection patches = new PatchCollection(configuration.getOverride());
        for (AgentService service : AGENT_SERVICES) {
            service.initialize(patches);
        }

        inst.addTransformer(patches.buildClassFileTransformer(), inst.isRetransformClassesSupported());
    }
}