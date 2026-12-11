const state = {
    learners: [],
    offering: null
};

function logApi(method, url, status, body) {
    const logBox = document.getElementById("activityLog");
    if (logBox.querySelector(".muted")) {
        logBox.innerHTML = "";
    }
    const entry = document.createElement("div");
    entry.className = "log-entry";
    const time = new Date().toLocaleTimeString();
    entry.innerHTML = `
        <div class="log-meta">[${time}] ${method} ${url} &rarr; HTTP ${status}</div>
        <div>${escapeHtml(JSON.stringify(body))}</div>
    `;
    logBox.prepend(entry);
}

function escapeHtml(str) {
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;");
}

async function apiRequest(method, url, payload, silent = false) {
    const options = {
        method,
        headers: { "Content-Type": "application/json" }
    };
    if (payload !== undefined) {
        options.body = JSON.stringify(payload);
    }
    const response = await fetch(url, options);
    let data = null;
    const text = await response.text();
    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        data = text;
    }
    if (!silent) {
        logApi(method, url, response.status, data);
    }
    return { status: response.status, data };
}

async function refreshAll() {
    const [learnersRes, statusRes] = await Promise.all([
        apiRequest("GET", "/api/learners", undefined, true),
        apiRequest("GET", "/api/offering/status", undefined, true)
    ]);
    state.learners = Array.isArray(learnersRes.data) ? learnersRes.data : [];
    state.offering = statusRes.data;
    renderOffering();
    renderLearners();
}

function renderOffering() {
    const o = state.offering;
    if (!o) return;
    document.getElementById("offeringMeta").textContent =
        `${o.offeringId} — ${o.courseCode}: ${o.title}`;
    document.getElementById("metricEnrolled").textContent =
        `${o.enrolledCount} / ${o.capacity}`;
    document.getElementById("metricWaitlist").textContent = String(o.waitlistCount);
    document.getElementById("resetCapacityInput").value = o.capacity;

    const learnerMap = new Map(state.learners.map(l => [l.learnerId, l]));

    const enrolledList = document.getElementById("enrolledList");
    if (!o.enrolledLearnerIds.length) {
        enrolledList.innerHTML = `<li class="muted">None enrolled</li>`;
    } else {
        enrolledList.innerHTML = o.enrolledLearnerIds.map((id, idx) => {
            const learner = learnerMap.get(id);
            const label = learner ? `${id} (${escapeHtml(learner.name)})` : id;
            return `<li class="queue-item">
                <span><strong>#${idx + 1}</strong> ${label}</span>
                <button class="btn btn-danger btn-sm" onclick="dropLearner('${escapeHtml(id)}')">Drop</button>
            </li>`;
        }).join("");
    }

    const waitlistList = document.getElementById("waitlistList");
    if (!o.waitlistedLearnerIds.length) {
        waitlistList.innerHTML = `<li class="muted">Waitlist is empty</li>`;
    } else {
        waitlistList.innerHTML = o.waitlistedLearnerIds.map((id, idx) => {
            const learner = learnerMap.get(id);
            const label = learner ? `${id} (${escapeHtml(learner.name)})` : id;
            const eligibleBadge = learner && !learner.prerequisiteCompleted
                ? `<span class="badge badge-warn">Ineligible (Skip &amp; Retain)</span>`
                : `<span class="badge badge-pass">Eligible</span>`;
            return `<li class="queue-item">
                <span><strong>FIFO #${idx + 1}</strong> ${label} ${eligibleBadge}</span>
                <button class="btn btn-ghost btn-sm" onclick="dropLearner('${escapeHtml(id)}')">Remove</button>
            </li>`;
        }).join("");
    }
}

function renderLearners() {
    const tbody = document.getElementById("learnersTableBody");
    if (!state.learners.length) {
        tbody.innerHTML = `<tr><td colspan="4" class="muted">No learners registered yet.</td></tr>`;
        return;
    }
    tbody.innerHTML = state.learners.map(l => {
        const badge = l.prerequisiteCompleted
            ? `<span class="badge badge-pass">Completed</span>`
            : `<span class="badge badge-fail">Missing</span>`;
        return `<tr>
            <td><strong>${escapeHtml(l.learnerId)}</strong></td>
            <td>${escapeHtml(l.name)}</td>
            <td>${badge}</td>
            <td class="actions-cell">
                <button class="btn btn-ghost btn-sm" onclick="togglePrerequisite('${escapeHtml(l.learnerId)}', '${escapeHtml(l.name)}', ${!l.prerequisiteCompleted})">Toggle Prereq</button>
                <button class="btn btn-primary btn-sm" onclick="enrollLearner('${escapeHtml(l.learnerId)}')">Enroll</button>
                <button class="btn btn-danger btn-sm" onclick="dropLearner('${escapeHtml(l.learnerId)}')">Drop</button>
            </td>
        </tr>`;
    }).join("");
}

async function upsertLearner(learnerId, name, prerequisiteCompleted, silent = false) {
    return apiRequest("PUT", `/api/learners/${encodeURIComponent(learnerId)}`, {
        name,
        prerequisiteCompleted
    }, silent);
}

async function togglePrerequisite(learnerId, name, newValue) {
    await upsertLearner(learnerId, name, newValue);
    await refreshAll();
}

async function enrollLearner(learnerId) {
    await apiRequest("POST", "/api/offering/enroll", { learnerId });
    await refreshAll();
}

async function dropLearner(learnerId) {
    await apiRequest("POST", "/api/offering/drop", { learnerId });
    await refreshAll();
}

async function resetOffering(capacity, silent = false) {
    return apiRequest("POST", "/api/offering/reset", { capacity }, silent);
}

async function seedSampleData() {
    await resetOffering(2);
    await upsertLearner("L1", "Alice", true);
    await upsertLearner("L2", "Bob", true);
    await upsertLearner("L3", "Charlie", true);
    await upsertLearner("L4", "Diana", true);
    await upsertLearner("L5", "Eve", false);
    await refreshAll();
}

// --- Automated Acceptance Test Suite ---
function assertEqual(actual, expected, message) {
    if (actual !== expected) {
        throw new Error(`${message}: expected ${JSON.stringify(expected)}, got ${JSON.stringify(actual)}`);
    }
}

function assertArrayEqual(actual, expected, message) {
    if (JSON.stringify(actual) !== JSON.stringify(expected)) {
        throw new Error(`${message}: expected ${JSON.stringify(expected)}, got ${JSON.stringify(actual)}`);
    }
}

async function setupBaseTestFixtures(capacity = 2) {
    await resetOffering(capacity, true);
    await upsertLearner("L1", "Alice", true, true);
    await upsertLearner("L2", "Bob", true, true);
    await upsertLearner("L3", "Charlie", true, true);
    await upsertLearner("L4", "Diana", true, true);
    await upsertLearner("L5", "Eve", false, true);
}

const TEST_CASES = [
    {
        id: "TC-01",
        name: "Enroll when capacity remains",
        run: async () => {
            await setupBaseTestFixtures(2);
            const res = await apiRequest("POST", "/api/offering/enroll", { learnerId: "L1" });
            assertEqual(res.status, 200, "HTTP status");
            assertEqual(res.data.status, "ENROLLED", "Enrollment status");
            const st = (await apiRequest("GET", "/api/offering/status", undefined, true)).data;
            assertArrayEqual(st.enrolledLearnerIds, ["L1"], "Enrolled list");
            assertEqual(st.waitlistCount, 0, "Waitlist count");
            return "L1 enrolled (1/2 capacity used, 0 waitlisted).";
        }
    },
    {
        id: "TC-02",
        name: "Join waitlist when course is full",
        run: async () => {
            await setupBaseTestFixtures(2);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L1" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L2" }, true);
            const res = await apiRequest("POST", "/api/offering/enroll", { learnerId: "L3" });
            assertEqual(res.status, 200, "HTTP status");
            assertEqual(res.data.status, "WAITLISTED", "Waitlist status");
            const st = (await apiRequest("GET", "/api/offering/status", undefined, true)).data;
            assertArrayEqual(st.enrolledLearnerIds, ["L1", "L2"], "Enrolled list");
            assertArrayEqual(st.waitlistedLearnerIds, ["L3"], "Waitlist queue");
            return "L3 placed on waitlist when capacity (2/2) was full.";
        }
    },
    {
        id: "TC-03",
        name: "Duplicate enrollment requests create no duplicates",
        run: async () => {
            await setupBaseTestFixtures(2);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L1" }, true);
            const dupEnrolled = await apiRequest("POST", "/api/offering/enroll", { learnerId: "L1" });
            assertEqual(dupEnrolled.data.status, "ALREADY_ENROLLED", "Duplicate enrolled");

            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L2" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L3" }, true);
            const dupWait = await apiRequest("POST", "/api/offering/enroll", { learnerId: "L3" });
            assertEqual(dupWait.data.status, "ALREADY_WAITLISTED", "Duplicate waitlisted");

            const st = (await apiRequest("GET", "/api/offering/status", undefined, true)).data;
            assertArrayEqual(st.enrolledLearnerIds, ["L1", "L2"], "Enrolled list");
            assertArrayEqual(st.waitlistedLearnerIds, ["L3"], "Waitlist queue");
            return "Returned ALREADY_ENROLLED and ALREADY_WAITLISTED with zero duplicate rows.";
        }
    },
    {
        id: "TC-04",
        name: "Drop promotes earliest eligible waitlisted learner (FIFO)",
        run: async () => {
            await setupBaseTestFixtures(2);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L1" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L2" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L3" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L4" }, true);

            const dropRes = await apiRequest("POST", "/api/offering/drop", { learnerId: "L1" });
            assertEqual(dropRes.data.status, "DROPPED_AND_PROMOTED", "Drop status");
            assertEqual(dropRes.data.promotedLearnerId, "L3", "Promoted learner");

            const st = (await apiRequest("GET", "/api/offering/status", undefined, true)).data;
            assertArrayEqual(st.enrolledLearnerIds, ["L2", "L3"], "Enrolled list");
            assertArrayEqual(st.waitlistedLearnerIds, ["L4"], "Waitlist queue");
            return "Dropping L1 promoted L3 ahead of L4 in strict FIFO order.";
        }
    },
    {
        id: "TC-05",
        name: "Prerequisite failure blocks enrollment and waitlisting",
        run: async () => {
            await setupBaseTestFixtures(2);
            const openRes = await apiRequest("POST", "/api/offering/enroll", { learnerId: "L5" });
            assertEqual(openRes.status, 422, "HTTP 422 when open");
            assertEqual(openRes.data.status, "PREREQUISITE_NOT_MET", "Status when open");

            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L1" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L2" }, true);
            const fullRes = await apiRequest("POST", "/api/offering/enroll", { learnerId: "L5" });
            assertEqual(fullRes.status, 422, "HTTP 422 when full");
            assertEqual(fullRes.data.status, "PREREQUISITE_NOT_MET", "Status when full");

            const st = (await apiRequest("GET", "/api/offering/status", undefined, true)).data;
            assertEqual(st.waitlistCount, 0, "Ineligible learner not waitlisted");
            return "L5 rejected with HTTP 422 PREREQUISITE_NOT_MET both when open and when full.";
        }
    },
    {
        id: "TC-06",
        name: "Ineligible front waitlisted learner is skipped and retained",
        run: async () => {
            await setupBaseTestFixtures(2);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L1" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L2" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L3" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L4" }, true);

            // L3 loses eligibility while at front of waitlist
            await upsertLearner("L3", "Charlie", false, true);
            const drop1 = await apiRequest("POST", "/api/offering/drop", { learnerId: "L1" });
            assertEqual(drop1.data.status, "DROPPED_AND_PROMOTED", "First drop status");
            assertEqual(drop1.data.promotedLearnerId, "L4", "L4 promoted past ineligible L3");

            let st = (await apiRequest("GET", "/api/offering/status", undefined, true)).data;
            assertArrayEqual(st.waitlistedLearnerIds, ["L3"], "L3 retained on waitlist");

            // L3 regains eligibility and is promoted on next drop
            await upsertLearner("L3", "Charlie", true, true);
            const drop2 = await apiRequest("POST", "/api/offering/drop", { learnerId: "L2" });
            assertEqual(drop2.data.status, "DROPPED_AND_PROMOTED", "Second drop status");
            assertEqual(drop2.data.promotedLearnerId, "L3", "L3 promoted after regaining eligibility");

            st = (await apiRequest("GET", "/api/offering/status", undefined, true)).data;
            assertArrayEqual(st.enrolledLearnerIds, ["L4", "L3"], "Final enrolled list");
            assertEqual(st.waitlistCount, 0, "Final waitlist empty");
            return "L3 skipped & retained when ineligible (L4 promoted), then promoted after regaining eligibility.";
        }
    },
    {
        id: "TC-07",
        name: "Invalid requests and repeated drops do not corrupt state",
        run: async () => {
            await setupBaseTestFixtures(2);
            const blankEnroll = await apiRequest("POST", "/api/offering/enroll", { learnerId: "" });
            assertEqual(blankEnroll.status, 400, "Blank enroll HTTP 400");
            assertEqual(blankEnroll.data.status, "INVALID_REQUEST", "Blank enroll status");

            const unknownDrop = await apiRequest("POST", "/api/offering/drop", { learnerId: "UNKNOWN" });
            assertEqual(unknownDrop.status, 400, "Unknown drop HTTP 400");
            assertEqual(unknownDrop.data.status, "INVALID_REQUEST", "Unknown drop status");

            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L1" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L2" }, true);
            await apiRequest("POST", "/api/offering/enroll", { learnerId: "L3" }, true);

            const rmWait = await apiRequest("POST", "/api/offering/drop", { learnerId: "L3" });
            assertEqual(rmWait.data.status, "REMOVED_FROM_WAITLIST", "Waitlist removal");

            const repeatWait = await apiRequest("POST", "/api/offering/drop", { learnerId: "L3" });
            assertEqual(repeatWait.data.status, "NOT_ENROLLED", "Repeat waitlist drop");

            const dropL1 = await apiRequest("POST", "/api/offering/drop", { learnerId: "L1" });
            assertEqual(dropL1.data.status, "DROPPED", "First drop L1");

            const repeatL1 = await apiRequest("POST", "/api/offering/drop", { learnerId: "L1" });
            assertEqual(repeatL1.data.status, "NOT_ENROLLED", "Repeat drop L1");

            const st = (await apiRequest("GET", "/api/offering/status", undefined, true)).data;
            assertArrayEqual(st.enrolledLearnerIds, ["L2"], "Remaining enrolled");
            assertEqual(st.waitlistCount, 0, "Waitlist empty");
            return "All invalid and repeated drop requests returned clear statuses with intact state.";
        }
    },
    {
        id: "TC-08",
        name: "Concurrent enrollment burst (10 parallel requests, capacity 2)",
        run: async () => {
            await resetOffering(2, true);
            const ids = Array.from({ length: 10 }, (_, i) => `C${i + 1}`);
            await Promise.all(ids.map((id, i) => upsertLearner(id, `Concurrent ${i + 1}`, true, true)));

            const results = await Promise.all(
                ids.map(id => apiRequest("POST", "/api/offering/enroll", { learnerId: id }, true))
            );
            const enrolled = results.filter(r => r.data && r.data.status === "ENROLLED").length;
            const waitlisted = results.filter(r => r.data && r.data.status === "WAITLISTED").length;
            assertEqual(enrolled, 2, "Concurrent enrolled count");
            assertEqual(waitlisted, 8, "Concurrent waitlisted count");

            const st = (await apiRequest("GET", "/api/offering/status", undefined, true)).data;
            assertEqual(st.enrolledCount, 2, "DB enrolled count");
            assertEqual(st.waitlistCount, 8, "DB waitlist count");
            assertEqual(new Set(st.enrolledLearnerIds).size, 2, "Unique enrolled IDs");
            assertEqual(new Set(st.waitlistedLearnerIds).size, 8, "Unique waitlisted IDs");
            return "10 parallel requests produced exactly 2 ENROLLED and 8 WAITLISTED with zero duplicates.";
        }
    }
];

function renderTestSuiteTable() {
    const tbody = document.getElementById("testSuiteBody");
    tbody.innerHTML = TEST_CASES.map((tc, idx) => `
        <tr id="tc-row-${tc.id}">
            <td><strong>${tc.id}</strong></td>
            <td>${escapeHtml(tc.name)}</td>
            <td id="tc-status-${tc.id}"><span class="badge badge-neutral">Pending</span></td>
            <td id="tc-detail-${tc.id}" class="muted">Ready to run</td>
            <td><button class="btn btn-ghost btn-sm" onclick="runSingleTest(${idx})">Run</button></td>
        </tr>
    `).join("");
}

async function runSingleTest(index) {
    const tc = TEST_CASES[index];
    const statusCell = document.getElementById(`tc-status-${tc.id}`);
    const detailCell = document.getElementById(`tc-detail-${tc.id}`);
    statusCell.innerHTML = `<span class="badge badge-warn">Running...</span>`;
    detailCell.textContent = "Executing...";
    const started = performance.now();
    try {
        const message = await tc.run();
        const elapsed = Math.round(performance.now() - started);
        statusCell.innerHTML = `<span class="badge badge-pass">PASS (${elapsed}ms)</span>`;
        detailCell.className = "";
        detailCell.textContent = message;
        await refreshAll();
        return true;
    } catch (err) {
        const elapsed = Math.round(performance.now() - started);
        statusCell.innerHTML = `<span class="badge badge-fail">FAIL (${elapsed}ms)</span>`;
        detailCell.className = "";
        detailCell.textContent = err.message || String(err);
        await refreshAll();
        return false;
    }
}

async function runAllTests() {
    const btn = document.getElementById("btnRunAllTests");
    const summary = document.getElementById("suiteSummary");
    btn.disabled = true;
    summary.textContent = "Running test suite...";
    const started = performance.now();
    let passed = 0;
    for (let i = 0; i < TEST_CASES.length; i++) {
        const ok = await runSingleTest(i);
        if (ok) passed++;
    }
    const elapsed = Math.round(performance.now() - started);
    const failed = TEST_CASES.length - passed;
    summary.innerHTML = failed === 0
        ? `<span class="badge badge-pass">${passed}/${TEST_CASES.length} Passed (${elapsed}ms)</span>`
        : `<span class="badge badge-fail">${passed}/${TEST_CASES.length} Passed, ${failed} Failed (${elapsed}ms)</span>`;
    btn.disabled = false;
}

// --- Event Listeners ---
document.getElementById("learnerForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const id = document.getElementById("learnerIdInput").value.trim();
    const name = document.getElementById("learnerNameInput").value.trim();
    const prereq = document.getElementById("learnerPrereqInput").checked;
    if (!id || !name) return;
    await upsertLearner(id, name, prereq);
    document.getElementById("learnerIdInput").value = "";
    document.getElementById("learnerNameInput").value = "";
    await refreshAll();
});

document.getElementById("btnEnrollManual").addEventListener("click", async () => {
    const id = document.getElementById("actionLearnerIdInput").value;
    await enrollLearner(id);
});

document.getElementById("btnDropManual").addEventListener("click", async () => {
    const id = document.getElementById("actionLearnerIdInput").value;
    await dropLearner(id);
});

document.getElementById("btnResetOffering").addEventListener("click", async () => {
    const cap = parseInt(document.getElementById("resetCapacityInput").value, 10) || 2;
    await resetOffering(cap);
    await refreshAll();
});

document.getElementById("btnSeedSample").addEventListener("click", seedSampleData);
document.getElementById("btnRefreshLearners").addEventListener("click", refreshAll);
document.getElementById("btnRefreshStatus").addEventListener("click", refreshAll);
document.getElementById("btnRunAllTests").addEventListener("click", runAllTests);
document.getElementById("btnClearLog").addEventListener("click", () => {
    document.getElementById("activityLog").innerHTML = `<div class="muted">Log cleared.</div>`;
});

renderTestSuiteTable();
refreshAll();
