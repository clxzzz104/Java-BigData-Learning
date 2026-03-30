const STORAGE_KEYS = {
    token: "authToken",
    role: "currentRole",
    displayName: "displayName",
    username: "currentUsername"
};

const ROLE_LABELS = {
    admin: "系统管理员",
    grid_operator: "电网人员",
    pile_operator: "桩企运维"
};

const authState = {
    token: localStorage.getItem(STORAGE_KEYS.token),
    role: localStorage.getItem(STORAGE_KEYS.role),
    displayName: localStorage.getItem(STORAGE_KEYS.displayName),
    username: localStorage.getItem(STORAGE_KEYS.username)
};
const dashboardState = {
    runtimeMode: "simulation"
};

const chartRegistry = {};
let toastTimer = null;

if (!authState.token) {
    window.location.href = "/login.html";
}

function $(id) {
    return document.getElementById(id);
}

function clearSession() {
    Object.values(STORAGE_KEYS).forEach((key) => localStorage.removeItem(key));
}

function roleLabel(role) {
    return ROLE_LABELS[role] || role || "未识别角色";
}

function showToast(message, type) {
    const toast = $("flashMessage");
    toast.hidden = false;
    toast.className = "toast " + (type || "");
    toast.textContent = message;

    window.clearTimeout(toastTimer);
    toastTimer = window.setTimeout(() => {
        toast.hidden = true;
        toast.className = "toast";
        toast.textContent = "";
    }, 2600);
}

function formatNumber(value, digits) {
    return Number(value || 0).toLocaleString("zh-CN", {
        minimumFractionDigits: digits || 0,
        maximumFractionDigits: digits || 0
    });
}

function formatDateTime(value) {
    if (!value) {
        return "--";
    }
    if (typeof value === "number") {
        return new Date(value).toLocaleString("zh-CN", { hour12: false });
    }
    return String(value).replace("T", " ");
}

async function apiRequest(url, options) {
    const config = options || {};
    const headers = new Headers(config.headers || {});
    headers.set("Authorization", "Bearer " + authState.token);

    if (!(config.body instanceof FormData) && config.method && config.method !== "GET" && !headers.has("Content-Type")) {
        headers.set("Content-Type", "application/json");
    }

    const response = await fetch(url, {
        method: config.method || "GET",
        headers,
        body: config.body
    });

    const contentType = response.headers.get("Content-Type") || "";
    const payload = contentType.includes("application/json") ? await response.json() : null;

    if (response.status === 401) {
        clearSession();
        window.location.href = "/login.html";
        return null;
    }

    if (response.status === 403) {
        throw new Error((payload && payload.message) || "当前账号没有执行此操作的权限");
    }

    if (!response.ok || (payload && payload.code !== 200)) {
        throw new Error((payload && payload.message) || "请求失败");
    }

    return payload;
}

function ensureChart(id) {
    if (!window.echarts) {
        return null;
    }
    if (!chartRegistry[id]) {
        chartRegistry[id] = echarts.init($(id));
    }
    return chartRegistry[id];
}

function renderComponentPills(components) {
    const container = $("componentPills");
    container.innerHTML = "";
    Object.entries(components || {}).forEach(([name, status]) => {
        const pill = document.createElement("span");
        pill.className = "component-pill";
        pill.textContent = name + ": " + status;
        container.appendChild(pill);
    });
}

function renderOverview(stats) {
    $("totalEvents").textContent = formatNumber(stats.totalEvents, 0);
    $("totalEnergy").textContent = formatNumber(stats.totalEnergy, 1) + " kWh";
    $("avgDuration").textContent = formatNumber(stats.avgDuration, 0) + " 分钟";
    $("stationCount").textContent = formatNumber(stats.stationCount, 0);
    $("vehicleCount").textContent = formatNumber(stats.vehicleCount, 0);
    $("provinceCount").textContent = formatNumber(stats.provinceCount, 0);
}

function renderProfile(profile) {
    authState.displayName = profile.displayName || authState.displayName || profile.username;
    localStorage.setItem(STORAGE_KEYS.displayName, authState.displayName);
    localStorage.setItem(STORAGE_KEYS.username, profile.username);

    $("displayName").textContent = authState.displayName;
    $("userMeta").textContent = [profile.username, profile.email || "未填写邮箱", profile.phone || "未填写手机号"].join(" · ");
    $("roleBadge").textContent = roleLabel(profile.role);

    $("profileDisplayName").value = profile.displayName || "";
    $("profileEmail").value = profile.email || "";
    $("profilePhone").value = profile.phone || "";
    $("profileProvince").value = profile.province || "";
    $("profileCity").value = profile.city || "";
}

function renderMetricCards(metrics) {
    const container = $("modelMetrics");
    const blocks = [
        { name: "ARIMA", data: metrics.arima || {} },
        { name: "LSTM", data: metrics.lstm || {} }
    ];

    container.innerHTML = blocks.map((block) => (
        "<article class=\"metric-card\">" +
            "<strong>" + block.name + "</strong>" +
            "<ul>" +
                "<li>RMSE: " + formatNumber(block.data.rmse, 2) + "</li>" +
                "<li>MAE: " + formatNumber(block.data.mae, 2) + "</li>" +
                "<li>MAPE: " + formatNumber((block.data.mape || 0) * 100, 2) + "%</li>" +
                "<li>R²: " + formatNumber(block.data.r2, 2) + "</li>" +
            "</ul>" +
        "</article>"
    )).join("");
}

function renderEvents(events) {
    const rows = (events || []).slice().reverse().map((event) => (
        "<tr>" +
            "<td>" + (event.eventId || "-") + "</td>" +
            "<td>" + (event.stationId || "-") + "</td>" +
            "<td>" + (event.vehicleId || "-") + "</td>" +
            "<td>" + (event.chargingEnergy ? formatNumber(event.chargingEnergy, 1) + " kWh" : "-") + "</td>" +
            "<td>" + (event.chargingDuration ? formatNumber(event.chargingDuration, 0) + " 分钟" : "-") + "</td>" +
            "<td>" + ([event.province, event.city].filter(Boolean).join(" / ") || "-") + "</td>" +
            "<td>" + (event.userType || "-") + "</td>" +
            "<td>" + (event.timeSlot || "-") + "</td>" +
        "</tr>"
    )).join("");
    $("eventTableBody").innerHTML = rows || "<tr><td colspan=\"8\" class=\"empty-cell\">暂无事件数据</td></tr>";
}

function renderAuditLogs(logs) {
    if (authState.role !== "admin") {
        return;
    }

    const rows = (logs || []).slice(0, 12).map((entry) => (
        "<tr>" +
            "<td>" + formatDateTime(entry.timestamp) + "</td>" +
            "<td>" + (entry.username || "-") + "</td>" +
            "<td>" + roleLabel(entry.role) + "</td>" +
            "<td>" + (entry.action || "-") + "</td>" +
            "<td>" + (entry.resource || "-") + "</td>" +
            "<td>" + (entry.status || "-") + "</td>" +
            "<td>" + (entry.details || "-") + "</td>" +
        "</tr>"
    )).join("");
    $("auditTableBody").innerHTML = rows || "<tr><td colspan=\"7\" class=\"empty-cell\">暂无审计日志</td></tr>";
}

function renderPieChart(id, items, field, colors) {
    const chart = ensureChart(id);
    if (!chart) {
        return;
    }
    chart.setOption({
        backgroundColor: "transparent",
        tooltip: { trigger: "item" },
        series: [{
            type: "pie",
            radius: id === "timeSlotChart" ? ["40%", "72%"] : "68%",
            label: { color: "#eef6ff" },
            data: (items || []).map((item) => ({ name: item.dimensionValue, value: item[field] })),
            color: colors
        }]
    });
}

function renderProvinceChart(items) {
    const chart = ensureChart("provinceChart");
    if (!chart) {
        return;
    }
    const sorted = (items || []).slice().sort((a, b) => b.totalEnergy - a.totalEnergy).slice(0, 6);
    chart.setOption({
        backgroundColor: "transparent",
        tooltip: { trigger: "axis" },
        grid: { left: 10, right: 10, bottom: 10, containLabel: true },
        xAxis: { type: "value", axisLabel: { color: "#9db2c7" } },
        yAxis: { type: "category", axisLabel: { color: "#eef6ff" }, data: sorted.map((item) => item.dimensionValue) },
        series: [{ type: "bar", data: sorted.map((item) => item.totalEnergy), itemStyle: { color: "#ffb55f", borderRadius: [0, 10, 10, 0] } }]
    });
}

function renderPredictionChart(payload) {
    const chart = ensureChart("predictionChart");
    if (!chart) {
        return;
    }
    const predictions = payload.predictions || [];
    chart.setOption({
        backgroundColor: "transparent",
        tooltip: { trigger: "axis" },
        legend: { data: ["预测充电量", "置信度"], textStyle: { color: "#9db2c7" } },
        grid: { left: 10, right: 20, bottom: 10, containLabel: true },
        xAxis: { type: "category", axisLabel: { color: "#9db2c7" }, data: predictions.map((item) => item.date) },
        yAxis: [
            { type: "value", axisLabel: { color: "#9db2c7" } },
            { type: "value", min: 0, max: 100, axisLabel: { color: "#9db2c7", formatter: "{value}%" } }
        ],
        series: [
            { name: "预测充电量", type: "bar", data: predictions.map((item) => item.predictedEnergy), itemStyle: { color: "#48c7c2", borderRadius: [10, 10, 0, 0] } },
            { name: "置信度", type: "line", yAxisIndex: 1, smooth: true, data: predictions.map((item) => Number(item.confidence || 0) * 100), lineStyle: { color: "#ffb55f", width: 3 }, itemStyle: { color: "#ffb55f" } }
        ]
    });
}

async function loadDashboardData() {
    const results = await Promise.all([
        apiRequest("/api/system/health"),
        apiRequest("/api/system/status"),
        apiRequest("/api/profile/me"),
        apiRequest("/api/analysis/overview"),
        apiRequest("/api/prediction/metrics"),
        apiRequest("/api/analysis/time-slot"),
        apiRequest("/api/analysis/province"),
        apiRequest("/api/analysis/vehicle-type"),
        apiRequest("/api/analysis/user-type"),
        apiRequest("/api/prediction/daily?days=7"),
        apiRequest("/api/analysis/events?limit=10"),
        authState.role === "admin" ? apiRequest("/api/audit/logs") : Promise.resolve(null)
    ]);

    $("systemHealth").textContent = results[0].data.status || "UP";
    dashboardState.runtimeMode = results[1].data.runtimeMode || "simulation";
    $("runtimeMode").textContent = dashboardState.runtimeMode;
    renderComponentPills(results[1].data.components || {});
    renderProfile(results[2].data);
    renderOverview(results[3].data);
    renderMetricCards(results[4].data);
    renderPieChart("timeSlotChart", results[5].data, "totalEnergy", ["#48c7c2", "#2c8df5", "#ffb55f"]);
    renderProvinceChart(results[6].data);
    renderPieChart("vehicleTypeChart", results[7].data, "chargingCount", ["#48c7c2", "#2c8df5", "#6be2a4"]);
    renderPieChart("userTypeChart", results[8].data, "chargingCount", ["#ffb55f", "#ff8a80", "#48c7c2"]);
    renderPredictionChart(results[9].data);
    renderEvents(results[10].data);
    if (results[11]) {
        renderAuditLogs(results[11].data);
    }
    $("overviewTimestamp").textContent = "上次刷新：" + new Date().toLocaleString("zh-CN", { hour12: false });
}

async function refreshDashboard(showSuccessToast) {
    try {
        await loadDashboardData();
        if (showSuccessToast) {
            showToast("看板已刷新", "success");
        }
    } catch (error) {
        showToast(error.message || "加载数据失败", "error");
    }
}

async function simulateData(count) {
    try {
        const payload = await apiRequest("/api/data/simulate?count=" + count, { method: "POST" });
        if (payload) {
            showToast(payload.message || "模拟数据已生成", "success");
            if (dashboardState.runtimeMode === "bigdata" || (payload.meta && payload.meta.processingMode === "async")) {
                return;
            }
            await refreshDashboard(false);
        }
    } catch (error) {
        showToast(error.message || "模拟数据生成失败", "error");
    }
}

async function uploadData(file) {
    if (!file) {
        return;
    }
    try {
        const formData = new FormData();
        formData.append("file", file);
        const payload = await apiRequest("/api/data/upload", { method: "POST", body: formData });
        if (payload) {
            showToast(payload.message || payload.data || "文件导入完成", "success");
            if (dashboardState.runtimeMode === "bigdata" || (payload.meta && payload.meta.processingMode === "async")) {
                return;
            }
            await refreshDashboard(false);
        }
    } catch (error) {
        showToast(error.message || "导入失败", "error");
    }
}

async function updateProfile(event) {
    event.preventDefault();
    try {
        const payload = await apiRequest("/api/profile/me", {
            method: "PUT",
            body: JSON.stringify({
                displayName: $("profileDisplayName").value.trim(),
                email: $("profileEmail").value.trim(),
                phone: $("profilePhone").value.trim(),
                province: $("profileProvince").value.trim(),
                city: $("profileCity").value.trim()
            })
        });
        if (payload) {
            renderProfile(payload.data);
            showToast("个人信息已更新", "success");
            await refreshDashboard(false);
        }
    } catch (error) {
        showToast(error.message || "更新个人信息失败", "error");
    }
}

async function changePassword(event) {
    event.preventDefault();
    try {
        const payload = await apiRequest("/api/profile/password", {
            method: "POST",
            body: JSON.stringify({
                oldPassword: $("passwordOld").value,
                newPassword: $("passwordNew").value
            })
        });
        if (payload) {
            $("passwordOld").value = "";
            $("passwordNew").value = "";
            showToast("密码已更新", "success");
            await refreshDashboard(false);
        }
    } catch (error) {
        showToast(error.message || "密码更新失败", "error");
    }
}

async function logout() {
    try {
        await apiRequest("/api/auth/logout", { method: "POST" });
    } catch (error) {
        showToast(error.message || "退出时发生错误", "error");
    } finally {
        clearSession();
        window.location.href = "/login.html";
    }
}

function bindEvents() {
    document.querySelectorAll("[data-simulate]").forEach((button) => {
        button.addEventListener("click", () => simulateData(button.dataset.simulate));
    });
    $("refreshButton").addEventListener("click", () => refreshDashboard(true));
    $("logoutButton").addEventListener("click", logout);
    $("profileForm").addEventListener("submit", updateProfile);
    $("passwordForm").addEventListener("submit", changePassword);
    $("dataUpload").addEventListener("change", (event) => {
        uploadData(event.target.files[0]);
        event.target.value = "";
    });
    window.addEventListener("resize", () => Object.values(chartRegistry).forEach((chart) => chart && chart.resize()));
}

document.addEventListener("DOMContentLoaded", async () => {
    $("displayName").textContent = authState.displayName || "读取中";
    $("userMeta").textContent = authState.username || "正在校验会话";
    $("roleBadge").textContent = roleLabel(authState.role);
    $("auditSection").classList.toggle("hidden", authState.role !== "admin");
    $("auditNav").classList.toggle("hidden", authState.role !== "admin");
    bindEvents();
    await refreshDashboard(false);
});
