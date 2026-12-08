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

package com.castlemock.repository.core.file.http.model;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.List;

/** A callback of a mock response, as the file of the project keeps it */
@XmlRootElement(name = "callback")
@XmlAccessorType(XmlAccessType.NONE)
public class MockCallbackFile {

    @XmlElement
    private String method;
    @XmlElement
    private String url;
    @XmlElementWrapper(name = "headers")
    @XmlElement(name = "header")
    private List<HttpHeaderFile> headers;
    @XmlElement
    private String body;
    @XmlElement
    private Integer delay;

    private MockCallbackFile() {

    }

    public MockCallbackFile(final String method, final String url, final List<HttpHeaderFile> headers,
                            final String body, final Integer delay) {
        this.method = method;
        this.url = url;
        this.headers = headers;
        this.body = body;
        this.delay = delay;
    }

    public String getMethod() {
        return method;
    }

    public String getUrl() {
        return url;
    }

    public List<HttpHeaderFile> getHeaders() {
        return headers == null ? List.of() : headers;
    }

    public String getBody() {
        return body;
    }

    public Integer getDelay() {
        return delay;
    }
}
