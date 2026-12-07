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

package io.github.lxgaming.agent.asm.model;

import io.github.lxgaming.agent.asm.annotation.Clear;
import io.github.lxgaming.agent.asm.annotation.Visit;
import io.github.lxgaming.agent.asm.annotation.VisitMethod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Type;

import java.lang.annotation.Annotation;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.util.Objects;

public class PatchDescriptor {

    // region Settings
    protected final boolean enabled;
    // endregion

    // region Reflection
    protected final @NotNull Class<?> clazz;
    protected final @NotNull Method method;
    protected final @NotNull MethodHandle methodHandle;
    protected @Nullable Object instance;
    // endregion

    // region Annotations
    protected final @NotNull Visit visit;
    protected final @NotNull VisitMethod visitMethod;
    protected @Nullable Annotation visitInsn;
    protected @Nullable Clear clear;
    // endregion

    public PatchDescriptor(boolean enabled, @NotNull Class<?> clazz, @NotNull Method method,
        @NotNull MethodHandle methodHandle, @Nullable Object instance, @NotNull Visit visit,
        @NotNull VisitMethod visitMethod, @Nullable Annotation visitInsn, @Nullable Clear clear) {
        this(enabled, clazz, method, methodHandle, visit, visitMethod);
        this.instance = instance;
        this.visitInsn = visitInsn;
        this.clear = clear;
    }

    public PatchDescriptor(boolean enabled, @NotNull Class<?> clazz, @NotNull Method method,
        @NotNull MethodHandle methodHandle, @NotNull Visit visit, @NotNull VisitMethod visitMethod) {
        this.enabled = enabled;
        this.clazz = clazz;
        this.method = method;
        this.methodHandle = methodHandle;
        this.visit = visit;
        this.visitMethod = visitMethod;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public @NotNull Class<?> getClazz() {
        return clazz;
    }

    public @NotNull Method getMethod() {
        return method;
    }

    public @NotNull MethodHandle getMethodHandle() {
        return methodHandle;
    }

    public @Nullable Object getInstance() {
        return instance;
    }

    public @NotNull Visit getVisit() {
        return visit;
    }

    public @NotNull VisitMethod getVisitMethod() {
        return visitMethod;
    }

    public @Nullable Annotation getVisitInsn() {
        return visitInsn;
    }

    public @Nullable Clear getClear() {
        return clear;
    }

    @Override
    public int hashCode() {
        return Objects.hash(enabled, clazz, method, methodHandle, instance, visit, visitMethod, visitInsn, clear);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }

        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }

        PatchDescriptor descriptor = (PatchDescriptor) obj;
        return enabled == descriptor.enabled
            && Objects.equals(clazz, descriptor.clazz)
            && Objects.equals(method, descriptor.method)
            && Objects.equals(methodHandle, descriptor.methodHandle)
            && Objects.equals(instance, descriptor.instance)
            && Objects.equals(visit, descriptor.visit)
            && Objects.equals(visitMethod, descriptor.visitMethod)
            && Objects.equals(visitInsn, descriptor.visitInsn)
            && Objects.equals(clear, descriptor.clear);
    }

    @Override
    public String toString() {
        return String.format("%s.%s%s", clazz.getName(), method.getName(), Type.getMethodDescriptor(method));
    }
}