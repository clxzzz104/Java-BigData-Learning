const LOGIN_STORAGE = {
    token: "authToken",
    role: "currentRole",
    displayName: "displayName",
    username: "currentUsername"
};

function saveLogin(payload) {
    localStorage.setItem(LOGIN_STORAGE.token, payload.token);
    localStorage.setItem(LOGIN_STORAGE.role, payload.role);
    localStorage.setItem(LOGIN_STORAGE.displayName, payload.displayName || payload.username);
    localStorage.setItem(LOGIN_STORAGE.username, payload.username);
}

function redirectToDashboard() {
    window.location.href = "/";
}

async function submitLogin(event) {
    event.preventDefault();

    const submitButton = document.getElementById("loginSubmit");
    const errorBox = document.getElementById("loginError");
    const username = document.getElementById("username").value.trim();
    const password = document.getElementById("password").value;

    errorBox.textContent = "";
    submitButton.disabled = true;
    submitButton.textContent = "登录中...";

    try {
        const response = await fetch("/api/auth/login", {
            method: "POST",
            headers: {
                "Content-Type": "application/json"
            },
            body: JSON.stringify({ username, password })
        });

        const payload = await response.json();
        if (!response.ok || payload.code !== 200) {
            throw new Error(payload.message || "登录失败");
        }

        saveLogin(payload.data);
        redirectToDashboard();
    } catch (error) {
        errorBox.textContent = error.message || "登录失败，请检查账号密码";
    } finally {
        submitButton.disabled = false;
        submitButton.textContent = "进入平台";
    }
}

function bindQuickAccounts() {
    document.querySelectorAll(".account-pill").forEach((button) => {
        button.addEventListener("click", () => {
            document.getElementById("username").value = button.dataset.username || "";
            document.getElementById("password").value = button.dataset.password || "";
            document.getElementById("loginError").textContent = "";
        });
    });
}

document.addEventListener("DOMContentLoaded", () => {
    if (localStorage.getItem(LOGIN_STORAGE.token)) {
        redirectToDashboard();
        return;
    }

    document.getElementById("loginForm").addEventListener("submit", submitLogin);
    bindQuickAccounts();
});
