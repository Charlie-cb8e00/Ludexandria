import { useContext } from "react";
import { AuthContext } from "./contextValue";

function readSession() {
    const token = localStorage.getItem("token");
    try {
        return { token, user: JSON.parse(localStorage.getItem("user") || "null") };
    } catch {
        return { token, user: null };
    }
}

export function useAuth() {
    const context = useContext(AuthContext);
    if (context) return context;
    return {
        ...readSession(),
        signIn(data) {
            const user = { email: data.email, nombre: data.nombre, rol: data.rol };
            localStorage.setItem("token", data.token);
            localStorage.setItem("user", JSON.stringify(user));
        },
        signOut() {
            localStorage.removeItem("token");
            localStorage.removeItem("user");
        },
    };
}
