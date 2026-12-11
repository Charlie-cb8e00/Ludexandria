import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import api, { getApiErrorMessage } from "../api/client";
import { useAuth } from "../context/useAuth";

export default function Login() {
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [error, setError] = useState("");
    const navigate = useNavigate();
    const { signIn } = useAuth();

    async function handleSubmit(e) {
        e.preventDefault();
        setError("");
        try {
            const { data } = await api.post("/auth/login", { email, password });
            if (typeof data?.token !== "string" || !data.token.trim()) {
                setError("El servidor no devolvió una sesión válida.");
                return;
            }
            signIn(data);
            navigate("/");
        } catch (err) {
            setError(getApiErrorMessage(err, "No se pudo iniciar sesión."));
        }
    }

    return (
        <div className="panel auth-card">
            <h1>Iniciar sesión</h1>
            <p>Ludexandria – Tu biblioteca de videojuegos</p>
            <form onSubmit={handleSubmit}>
                <label>
                    Email
                    <input
                        type="email"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        required
                    />
                </label>
                <label>
                    Contraseña
                    <input
                        type="password"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        required
                    />
                </label>
                {error && <p className="alert alert--error" role="alert">{error}</p>}
                <button type="submit">Iniciar sesión</button>
            </form>
            <p>
                <Link to="/recuperar-password">¿Has olvidado tu contraseña?</Link>
            </p>
            <p>
                ¿No tienes cuenta? <Link to="/register">Regístrate</Link>
            </p>
        </div>
    );
}