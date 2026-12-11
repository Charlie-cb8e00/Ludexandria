import { useEffect, useMemo, useState } from "react";
import { AuthContext } from "./contextValue";

function readSession() {
    const token = localStorage.getItem("token");
    try {
        return { token, user: JSON.parse(localStorage.getItem("user") || "null") };
    } catch {
        return { token, user: null };
    }
}

export function AuthProvider({ children }) {
    const [session, setSession] = useState(readSession);

    useEffect(() => {
        const syncSession = () => setSession(readSession());
        window.addEventListener("storage", syncSession);
        window.addEventListener("auth:logout", syncSession);
        return () => {
            window.removeEventListener("storage", syncSession);
            window.removeEventListener("auth:logout", syncSession);
        };
    }, []);

    const value = useMemo(() => ({
        ...session,
        signIn(data) {
            const user = { email: data.email, nombre: data.nombre, rol: data.rol };
            localStorage.setItem("token", data.token);
            localStorage.setItem("user", JSON.stringify(user));
            setSession({ token: data.token, user });
        },
        signOut() {
            localStorage.removeItem("token");
            localStorage.removeItem("user");
            setSession({ token: null, user: null });
        },
    }), [session]);

    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
