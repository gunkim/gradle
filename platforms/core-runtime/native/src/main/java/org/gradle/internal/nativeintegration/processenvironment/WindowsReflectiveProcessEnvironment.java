/*
 * Copyright 2025 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.gradle.internal.nativeintegration.processenvironment;

import org.gradle.internal.nativeintegration.EnvironmentModificationResult;
import org.gradle.internal.nativeintegration.NativeIntegrationException;
import org.gradle.internal.nativeintegration.ProcessEnvironment;
import org.gradle.internal.nativeintegration.ReflectiveEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.Map;

/**
 * Windows-specific ProcessEnvironment implementation that uses pure Java reflection
 * to modify environment variables. This is used as a fallback when native-platform
 * is not available (e.g., on Windows ARM64 where native binaries are missing).
 *
 * <p>This implementation uses {@link ReflectiveEnvironment} to directly manipulate
 * the JVM's internal environment variable maps via reflection.</p>
 */
public class WindowsReflectiveProcessEnvironment implements ProcessEnvironment {
    private static final Logger LOGGER = LoggerFactory.getLogger(WindowsReflectiveProcessEnvironment.class);

    private final ReflectiveEnvironment reflectiveEnvironment = new ReflectiveEnvironment();
    private final Long pid;

    public WindowsReflectiveProcessEnvironment() {
        this.pid = extractPIDFromRuntimeMXBeanName();
    }

    /**
     * The default format of the name of the Runtime MX bean is PID@HOSTNAME.
     * The PID is parsed assuming that is the format.
     */
    private Long extractPIDFromRuntimeMXBeanName() {
        Long pid = null;
        String runtimeMXBeanName = ManagementFactory.getRuntimeMXBean().getName();
        int separatorPos = runtimeMXBeanName.indexOf('@');
        if (separatorPos > -1) {
            try {
                pid = Long.parseLong(runtimeMXBeanName.substring(0, separatorPos));
            } catch (NumberFormatException e) {
                LOGGER.debug("Failed to parse PID from Runtime MX bean name: " + runtimeMXBeanName);
            }
        } else {
            LOGGER.debug("Failed to parse PID from Runtime MX bean name");
        }
        return pid;
    }

    @Override
    public EnvironmentModificationResult maybeSetEnvironment(Map<String, String> source) {
        try {
            for (Map.Entry<String, String> entry : source.entrySet()) {
                if (entry.getValue() == null) {
                    reflectiveEnvironment.unsetenv(entry.getKey());
                } else {
                    reflectiveEnvironment.setenv(entry.getKey(), entry.getValue());
                }
            }
            return EnvironmentModificationResult.SUCCESS;
        } catch (Exception e) {
            LOGGER.debug("Failed to set environment variables via reflection", e);
            return EnvironmentModificationResult.UNSUPPORTED_ENVIRONMENT;
        }
    }

    @Override
    public void removeEnvironmentVariable(String name) throws NativeIntegrationException {
        try {
            reflectiveEnvironment.unsetenv(name);
        } catch (Exception e) {
            throw new NativeIntegrationException("Failed to remove environment variable: " + name, e);
        }
    }

    @Override
    public EnvironmentModificationResult maybeRemoveEnvironmentVariable(String name) {
        try {
            reflectiveEnvironment.unsetenv(name);
            return EnvironmentModificationResult.SUCCESS;
        } catch (Exception e) {
            LOGGER.debug("Failed to remove environment variable: " + name, e);
            return EnvironmentModificationResult.UNSUPPORTED_ENVIRONMENT;
        }
    }

    @Override
    public void setEnvironmentVariable(String name, String value) throws NativeIntegrationException {
        try {
            if (value == null) {
                reflectiveEnvironment.unsetenv(name);
            } else {
                reflectiveEnvironment.setenv(name, value);
            }
        } catch (Exception e) {
            throw new NativeIntegrationException("Failed to set environment variable: " + name, e);
        }
    }

    @Override
    public EnvironmentModificationResult maybeSetEnvironmentVariable(String name, String value) {
        try {
            if (value == null) {
                reflectiveEnvironment.unsetenv(name);
            } else {
                reflectiveEnvironment.setenv(name, value);
            }
            return EnvironmentModificationResult.SUCCESS;
        } catch (Exception e) {
            LOGGER.debug("Failed to set environment variable: " + name, e);
            return EnvironmentModificationResult.UNSUPPORTED_ENVIRONMENT;
        }
    }

    @Override
    public File getProcessDir() throws NativeIntegrationException {
        throw new NativeIntegrationException("Getting process directory is not supported on this platform");
    }

    @Override
    public void setProcessDir(File processDir) throws NativeIntegrationException {
        throw new NativeIntegrationException("Setting process directory is not supported on this platform");
    }

    @Override
    public boolean maybeSetProcessDir(File processDir) {
        // Cannot change process directory via pure Java
        return false;
    }

    @Override
    public Long getPid() throws NativeIntegrationException {
        if (pid != null) {
            return pid;
        }
        throw new NativeIntegrationException("Unable to determine process PID");
    }

    @Override
    public Long maybeGetPid() {
        return pid;
    }

    @Override
    public boolean maybeDetachProcess() {
        // Cannot detach process via pure Java
        return false;
    }

    @Override
    public void detachProcess() {
        throw new NativeIntegrationException("Process detachment is not supported on this platform");
    }
}
