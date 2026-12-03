const Api = (() => {
    const TOKEN_KEY = 'teamup_jwt';

    function getToken() {
        return localStorage.getItem(TOKEN_KEY);
    }

    function setToken(token) {
        if (token) {
            localStorage.setItem(TOKEN_KEY, token);
        } else {
            localStorage.removeItem(TOKEN_KEY);
        }
    }

    async function request(path, options = {}, overrideToken = null) {
        const token = overrideToken || getToken();
        const headers = {
            'Content-Type': 'application/json',
            ...(options.headers || {})
        };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }

        const response = await fetch(path, { ...options, headers });
        if (response.status === 204) {
            return null;
        }
        const text = await response.text();
        let data = null;
        try {
            data = text ? JSON.parse(text) : null;
        } catch {
            data = { message: text };
        }

        if (!response.ok) {
            const msg = (data && data.message) || `Request failed (${response.status})`;
            const err = new Error(msg);
            err.status = response.status;
            err.payload = data;
            throw err;
        }
        return data;
    }

    return {
        getToken,
        setToken,
        get: (path, token) => request(path, { method: 'GET' }, token),
        post: (path, body, token) => request(path, { method: 'POST', body: body ? JSON.stringify(body) : undefined }, token),
        put: (path, body, token) => request(path, { method: 'PUT', body: body ? JSON.stringify(body) : undefined }, token),
        patch: (path, body, token) => request(path, { method: 'PATCH', body: body ? JSON.stringify(body) : undefined }, token),
        del: (path, token) => request(path, { method: 'DELETE' }, token)
    };
})();

