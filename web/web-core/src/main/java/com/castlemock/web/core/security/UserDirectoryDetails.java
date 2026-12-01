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

package com.castlemock.web.core.security;

import java.util.Optional;

/**
 * What the directory (LDAP) says about a user besides the login: a photo and a team. It only
 * exists while the LDAP login is switched on, and each of the two is on only when the name of
 * its attribute is set.
 */
public interface UserDirectoryDetails {

    /** @return true when the photo of a user is read from the directory */
    boolean isPhotoEnabled();

    /** @return true when the team of a user is read from the directory */
    boolean isTeamEnabled();

    /**
     * @return The photo of the user as a small JPEG picture, empty when the user has none
     */
    Optional<byte[]> findPhoto(String userId);

    /** Removes the stored photo of a user that is deleted */
    void deletePhoto(String userId);

}
