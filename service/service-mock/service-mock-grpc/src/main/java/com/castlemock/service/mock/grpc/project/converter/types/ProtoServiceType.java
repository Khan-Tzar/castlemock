/*
 * Copyright 2018 Karl Dahlgren
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.castlemock.service.mock.grpc.project.converter.types;

import java.util.Objects;
import java.util.Set;

public final class ProtoServiceType {

    private final String name;
    private final Set<ProtoServiceTypeMethod> methods;

    private ProtoServiceType(final Builder builder){
        this.name = Objects.requireNonNull(builder.name);
        this.methods = Objects.requireNonNull(builder.methods);
    }

    public String getName() {
        return name;
    }

    public Set<ProtoServiceTypeMethod> getMethods() {
        return methods;
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder{

        private String name;
        private Set<ProtoServiceTypeMethod> methods;

        private Builder(){

        }

        public Builder name(final String name){
            this.name = name;
            return this;
        }

        public Builder methods(final Set<ProtoServiceTypeMethod> methods){
            this.methods = methods;
            return this;
        }

        public ProtoServiceType build(){
            return new ProtoServiceType(this);
        }
    }



}
