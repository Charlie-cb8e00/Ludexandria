import { useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import api, { getApiErrorMessage } from "../api/client";
import { useAuth } from "../context/useAuth";

const CONFIRM_WORD = "ELIMINAR";

export default function DeleteAccount() {
    const [password, setPassword] = useState("");
    const [confirmText, setConfirmText] = useState("");
    const [error, setError] = useState("");
    const [loading, setLoading] = useState(false);
    const dialogRef = useRef(null);
    const navigate = useNavigate();
    const { user, signOut } = useAuth();

    const canContinue = password.length > 0 && confirmText.trim() === CONFIRM_WORD;

    function handleSubmit(e) {
        e.preventDefault();
        setError("");
        if (!canContinue) return;
        dialogRef.current?.showModal();
    }

    function closeDialog() {
        dialogRef.current?.close();
    }

    async function deleteAccount() {
        setLoading(true);
        setError("");
        try {
            await api.delete("/auth/cuenta", { data: { password } });
            closeDialog();
            signOut();
            navigate("/login", { replace: true });
        } catch (err) {
            closeDialog();
            setError(getApiErrorMessage(err, "No se pudo eliminar la cuenta."));
        } finally {
            setLoading(false);
        }
    }

    return (
        <div className="panel auth-card delete-account">
            <h1>Eliminar cuenta</h1>
            <p>
                {user?.email
                    ? <>Vas a eliminar la cuenta <strong>{user.email}</strong>.</>
                    : "Vas a eliminar tu cuenta de Ludexandria."}
            </p>

            <div className="alert alert--error" role="note">
                <strong>Esta acción es permanente.</strong>
                <ul className="delete-account__list">
                    <li>Se borrará tu biblioteca de juegos, con tus estados, notas y horas.</li>
                    <li>Se borrará el historial de recomendaciones de la IA.</li>
                    <li>No podrás recuperar los datos ni volver a usar esta sesión.</li>
                </ul>
            </div>

            <form onSubmit={handleSubmit}>
                <label>
                    Contraseña actual
                    <input
                        type="password"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        autoComplete="current-password"
                        required
                    />
                </label>
                <label>
                    Escribe {CONFIRM_WORD} para confirmar
                    <input
                        type="text"
                        value={confirmText}
                        onChange={(e) => setConfirmText(e.target.value)}
                        autoComplete="off"
                        placeholder={CONFIRM_WORD}
                        required
                    />
                </label>
                {error && <p className="alert alert--error" role="alert">{error}</p>}
                <button type="submit" className="btn btn--danger" disabled={!canContinue || loading}>
                    Eliminar mi cuenta
                </button>
            </form>
            <p>
                <Link to="/perfil">Cancelar y volver al perfil</Link>
            </p>

            <dialog ref={dialogRef} className="modal" aria-labelledby="delete-account-title">
                <h2 id="delete-account-title">¿Eliminar la cuenta definitivamente?</h2>
                <p>Se borrarán tu cuenta y todos tus datos. No se puede deshacer.</p>
                <div className="modal__actions">
                    <button type="button" className="btn--ghost" onClick={closeDialog} disabled={loading}>
                        Cancelar
                    </button>
                    <button type="button" className="btn--danger" onClick={deleteAccount} disabled={loading}>
                        {loading ? "Eliminando…" : "Sí, eliminar"}
                    </button>
                </div>
            </dialog>
        </div>
    );
}
