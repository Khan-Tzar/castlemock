/*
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


package com.castlemock.web.core.contact;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * Whom the users of this installation ask for an account, a role or help.
 *
 * @param name  The name of the team, empty when it is not set
 * @param email The address of the team, empty when it is not set
 */
public record Contact(String name, String email) {

    public Contact {
        name = name == null ? "" : name;
        email = email == null ? "" : email;
    }

    @JsonIgnore
    public boolean isEmpty() {
        return name.isEmpty() && email.isEmpty();
    }

}
