/*
 Copyright 2020 Karl Dahlgren

 Licensed under the Apache License, Version 2.0 (the "License");
 you may not use this file except in compliance with the License.
 You may obtain a copy of the License at

   http://www.apache.org/licenses/LICENSE-2.0

 Unless required by applicable law or agreed to in writing, software
 distributed under the License is distributed on an "AS IS" BASIS,
 WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 See the License for the specific language governing permissions and
 limitations under the License.
 */

import React, {PureComponent} from 'react';
import axios from "axios";
import {faUserCircle} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";

/**
 * The photo of a user from the directory (LDAP). The picture is asked for once; a user without a
 * photo, a local user and an installation without photos all get the neutral picture.
 *
 * Properties: url (where the photo is), size (pixels), className, fallback (shown without a photo)
 */
class UserPhoto extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {
            photo: null
        };
        this.mounted = false;
    }

    componentDidMount() {
        this.mounted = true;
        this.load();
    }

    componentDidUpdate(previous) {
        if (previous.url !== this.props.url) {
            this.release();
            this.setState({ photo: null });
            this.load();
        }
    }

    componentWillUnmount() {
        this.mounted = false;
        this.release();
    }

    release() {
        if (this.objectUrl != null) {
            URL.revokeObjectURL(this.objectUrl);
            this.objectUrl = null;
        }
    }

    load() {
        if (this.props.url == null) {
            return;
        }
        const url = this.props.url;
        axios
            .get(url, { responseType: "blob" })
            .then(response => {
                // 204: the user has no photo
                if (!this.mounted || url !== this.props.url || response.status !== 200
                    || response.data == null || response.data.size === 0) {
                    return;
                }
                this.objectUrl = URL.createObjectURL(response.data);
                this.setState({ photo: this.objectUrl });
            })
            .catch(() => {
                // Not logged in, an older server or no answer: the neutral picture stays
            });
    }

    render() {
        const size = this.props.size == null ? 96 : this.props.size;
        if (this.state.photo == null) {
            if (this.props.fallback != null) {
                return this.props.fallback;
            }
            return (
                <FontAwesomeIcon icon={faUserCircle} className={"user-photo-neutral " + (this.props.className || "")}
                                 style={{fontSize: size + "px", color: "#b0b0b0"}}/>
            );
        }
        return (
            <img src={this.state.photo} alt="" className={"user-photo " + (this.props.className || "")}
                 style={{width: size + "px", height: size + "px", borderRadius: "50%", objectFit: "cover"}}/>
        );
    }
}

export default UserPhoto;
