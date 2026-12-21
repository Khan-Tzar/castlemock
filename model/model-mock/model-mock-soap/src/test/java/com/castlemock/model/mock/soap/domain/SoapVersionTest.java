/*
 * Copyright 2026 Karl Dahlgren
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

package com.castlemock.model.mock.soap.domain;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SoapVersionTest {

    @Test
    @DisplayName("SOAP 1.2 content type")
    void testConvertSoap12() {
        Assertions.assertEquals(SoapVersion.SOAP12, SoapVersion.convert("application/soap+xml; charset=utf-8"));
    }

    @Test
    @DisplayName("SOAP 1.1 content type")
    void testConvertSoap11() {
        Assertions.assertEquals(SoapVersion.SOAP11, SoapVersion.convert("text/xml; charset=utf-8"));
    }

    @Test
    @DisplayName("No content type is read as SOAP 1.1 (CASTLEMOCK-0074)")
    void testConvertNull() {
        Assertions.assertEquals(SoapVersion.SOAP11, SoapVersion.convert(null));
    }
}
