package com.castlemock.service.mock.grpc.project.converter;

import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileType;

import java.util.Set;

public final class GrpcProtoServiceConverterResult {

    private final String name;
    private final String definition;
    private final Set<GrpcProtoService> protoServices;
    private final GrpcProtoFileType resourceType;


    private GrpcProtoServiceConverterResult(final Builder builder) {
        this.name = builder.name;
        this.definition = builder.definition;
        this.protoServices = builder.protoServices;
        this.resourceType = builder.resourceType;
    }

    public String getName() {
        return name;
    }

    public String getDefinition() {
        return definition;
    }

    public Set<GrpcProtoService> getProtoServices() {
        return protoServices;
    }

    public GrpcProtoFileType getResourceType() {
        return resourceType;
    }

    public static Builder builder(){
        return new Builder();
    }

    public static final class Builder {
        private String name;
        private String definition;
        private Set<GrpcProtoService> protoServices;
        private GrpcProtoFileType resourceType;

        public Builder name(final String name){
            this.name = name;
            return this;
        }

        public Builder definition(final String definition){
            this.definition = definition;
            return this;
        }

        public Builder protoServices(final Set<GrpcProtoService> protoServices){
            this.protoServices = protoServices;
            return this;
        }

        public Builder resourceType(final GrpcProtoFileType resourceType){
            this.resourceType = resourceType;
            return this;
        }

        public GrpcProtoServiceConverterResult build(){
            return new GrpcProtoServiceConverterResult(this);
        }

    }
}
