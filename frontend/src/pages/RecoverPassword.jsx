import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import api, { getApiErrorMessage } from "../api/client";

const MIN_PASSWORD = 6;

// Una sola página con dos pasos: sin ?token= se pide el email; con ?token= se elige la nueva contraseña.
export default function RecoverPassword() {
    const [searchParams] = useSearchParams();
    const token = searchParams.get("token")?.trim() || "";
    return token ? <ResetStep token={token} /> : <RequestStep />;
}

function RequestStep() {
    const [email, setEmail] = useState("");
    const [error, setError] = useState("");
    const [sent, setSent] = useState(false);
    const [loading, setLoading] = useState(false);

    async function handleSubmit(e) {
        e.preventDefault();
        setError("");
        setLoading(true);
        try {
            await api.post("/auth/recuperar-password", { email });
            setSent(true);
        } catch (err) {
            setError(getApiErrorMessage(err, "No se pudo enviar el correo de recuperación."));
        } finally {
            setLoading(false);
        }
    }

    return (
        <div className="panel auth-card">
            <h1>Recuperar contraseña</h1>
            <p>Te enviaremos un enlace para elegir una contraseña nueva.</p>
            {sent ? (
                <p className="alert alert--success" role="status">
                    Si existe una cuenta con ese email, recibirás en unos minutos un enlace para restablecer
                    tu contraseña. Revisa también la carpeta de spam.
                </p>
            ) : (
                <form onSubmit={handleSubmit}>
                    <label>
                        Email
                        <input
                            type="email"
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                            autoComplete="email"
                            required
                        />
                    </label>
                    {error && <p className="alert alert--error" role="alert">{error}</p>}
                    <button type="submit" disabled={loading}>
                        {loading ? "Enviando…" : "Enviar enlace"}
                    </button>
                </form>
            )}
            <p>
                <Link to="/login">Volver a iniciar sesión</Link>
            </p>
        </div>
    );
}

function ResetStep({ token }) {
    const [password, setPassword] = useState("");
    const [confirm, setConfirm] = useState("");
    const [error, setError] = useState("");
    const [done, setDone] = useState(false);
    const [loading, setLoading] = useState(false);

    async function handleSubmit(e) {
        e.preventDefault();
        setError("");

        if (password.length < MIN_PASSWORD) {
            setError(`La contraseña debe tener al menos ${MIN_PASSWORD} caracteres`);
            return;
        }
        if (password !== confirm) {
            setError("Las contraseñas no coinciden");
            return;
        }

        setLoading(true);
        try {
            await api.post("/auth/restablecer-password", { token, password });
            setDone(true);
        } catch (err) {
            setError(getApiErrorMessage(err, "El enlace no es válido o ha caducado. Solicita uno nuevo."));
        } finally {
            setLoading(false);
        }
    }

    return (
        <div className="panel auth-card">
            <h1>Nueva contraseña</h1>
            <p>Elige una contraseña nueva para tu cuenta de Ludexandria.</p>
            {done ? (
                <>
                    <p className="alert alert--success" role="status">
                        Contraseña actualizada. Ya puedes iniciar sesión.
                    </p>
                    <Link to="/login" className="btn btn--primary">Iniciar sesión</Link>
                </>
            ) : (
                <form onSubmit={handleSubmit}>
                    <label>
                        Nueva contraseña
                        <input
                            type="password"
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            autoComplete="new-password"
                            required
                            minLength={MIN_PASSWORD}
                        />
                    </label>
                    <label>
                        Repite la contraseña
                        <input
                            type="password"
                            value={confirm}
                            onChange={(e) => setConfirm(e.target.value)}
                            autoComplete="new-password"
                            required
                            minLength={MIN_PASSWORD}
                        />
                    </label>
                    {error && <p className="alert alert--error" role="alert">{error}</p>}
                    <button type="submit" disabled={loading}>
                        {loading ? "Guardando…" : "Cambiar contraseña"}
                    </button>
                </form>
            )}
            {!done && (
                <p>
                    ¿El enlace ha caducado? <Link to="/recuperar-password">Solicita uno nuevo</Link>
                </p>
            )}
        </div>
    );
}
