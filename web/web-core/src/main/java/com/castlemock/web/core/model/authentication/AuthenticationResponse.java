/*
 * Copyright 2020 Karl Dahlgren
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

package com.castlemock.web.core.model.authentication;

import com.castlemock.model.core.user.Role;
import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonPOJOBuilder;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Objects;

@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = AuthenticationResponse.Builder.class)
public class AuthenticationResponse {

    private final String token;
    private final String username;
    private final Role role;
    private final Boolean ldapLinkOffered;
    private final Boolean passwordChangeRequired;

    private AuthenticationResponse(final Builder builder) {
        this.token = Objects.requireNonNull(builder.token, "token");
        this.username = Objects.requireNonNull(builder.username, "username");
        this.role = Objects.requireNonNull(builder.role, "role");
        this.ldapLinkOffered = builder.ldapLinkOffered;
        this.passwordChangeRequired = builder.passwordChangeRequired;
    }

    /**
     * Only there, and true, while the user still has the password that the installation gave.
     * The token then opens nothing but the profile and the change of the password:
     * PUT /api/rest/core/profile/password.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public Boolean getPasswordChangeRequired() {
        return passwordChangeRequired;
    }

    /**
     * Only there, and true, when the user signed in with a local account while LDAP has an account
     * with the same name. The login page then offers to connect the two. It is an offer, the user
     * is logged in either way.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public Boolean getLdapLinkOffered() {
        return ldapLinkOffered;
    }

    public String getToken() {
        return token;
    }

    public String getUsername() {
        return username;
    }

    public Role getRole() {
        return role;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final AuthenticationResponse that = (AuthenticationResponse) o;
        return Objects.equals(token, that.token);
    }

    @Override
    public int hashCode() {
        return Objects.hash(token);
    }

    @Override
    public String toString() {
        return "AuthenticationResponse{" +
                "token='" + token + '\'' +
                '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        private String token;
        private String username;
        private Role role;
        private Boolean ldapLinkOffered;
        private Boolean passwordChangeRequired;

        private Builder() {
        }


        public Builder token(final String token) {
            this.token = token;
            return this;
        }

        public Builder username(final String username) {
            this.username = username;
            return this;
        }

        public Builder role(final Role role) {
            this.role = role;
            return this;
        }

        public Builder ldapLinkOffered(final Boolean ldapLinkOffered) {
            this.ldapLinkOffered = ldapLinkOffered;
            return this;
        }

        public Builder passwordChangeRequired(final Boolean passwordChangeRequired) {
            this.passwordChangeRequired = passwordChangeRequired;
            return this;
        }

        public AuthenticationResponse build() {
            return new AuthenticationResponse(this);
        }
    }
}
