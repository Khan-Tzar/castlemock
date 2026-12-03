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

import axios from "axios";

// How often the mocks are called. The numbers come in one request per page and are joined to
// the rows of the table, so that the two columns sort like the others.

const DAYS = 30;

const loadProjectsUsage = () => axios
    .get(process.env.PUBLIC_URL + "/api/rest/core/usage/projects", {params: {days: DAYS}})
    .then(response => response.data)
    .catch(() => null);

const loadProjectUsage = (type, projectId) => axios
    .get(process.env.PUBLIC_URL + "/api/rest/core/usage/project/" + type + "/" + projectId, {params: {days: DAYS}})
    .then(response => response.data)
    .catch(() => null);

const sinceText = (usage) => usage && usage.since
    ? "Counted since " + new Date(usage.since).toLocaleDateString() + ". A mock that was not called since then shows 0."
    : "";

/**
 * @param rows  The rows of the table
 * @param usage What loadProjectUsage gave
 * @param level group (port or application), resource, target (operation or method) or response
 */
const withUsage = (rows, usage, level) => {
    if (!rows) {
        return rows;
    }
    const numbers = (usage && usage[level]) || {};
    return rows.map(row => {
        const found = numbers[row.id];
        return {...row, usageCalls: found ? found.lastDays : 0, usageLastCall: found && found.lastCall ? found.lastCall : 0};
    });
};

/** The project list: the numbers are by project id and type */
const withProjectsUsage = (projects, usage) => {
    if (!projects) {
        return projects;
    }
    const byId = {};
    ((usage && usage.projects) || []).forEach(project => { byId[project.type + ":" + project.id] = project; });
    return projects.map(project => {
        const found = byId[project.type + ":" + project.id];
        return {...project, usageCalls: found ? found.lastDays : 0, usageLastCall: found && found.lastCall ? found.lastCall : 0};
    });
};

const lastCallFormat = (cell) => cell ? new Date(cell).toLocaleString() : "never";

/** The two columns; the usage is passed so that the title of the header can say since when it counts */
const usageColumns = (getUsage) => [{
    dataField: 'usageCalls',
    text: 'Calls, ' + DAYS + ' days',
    sort: true,
    headerAttrs: () => ({title: sinceText(getUsage())}),
    headerStyle: {width: '120px'}
}, {
    dataField: 'usageLastCall',
    text: 'Last called',
    sort: true,
    formatter: lastCallFormat,
    headerAttrs: () => ({title: sinceText(getUsage())}),
    headerStyle: {width: '190px'}
}];

export {loadProjectsUsage, loadProjectUsage, withUsage, withProjectsUsage, usageColumns, sinceText, lastCallFormat};
