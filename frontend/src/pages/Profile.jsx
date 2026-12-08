import { useAuth } from "../context/useAuth";

export default function Profile() {
    const { user } = useAuth();
    const profile = user && typeof user.email === "string" && typeof user.nombre === "string"
        ? user
        : null;

    return (
        <section aria-labelledby="profile-title">
            <h1 id="profile-title">Perfil</h1>
            {profile ? (
                <dl>
                    <div>
                        <dt>Nombre</dt>
                        <dd>{profile.nombre}</dd>
                    </div>
                    <div>
                        <dt>Email</dt>
                        <dd>{profile.email}</dd>
                    </div>
                    <div>
                        <dt>Tipo de cuenta</dt>
                        <dd>{profile.rol === "ADMIN" ? "Administrador" : "Usuario"}</dd>
                    </div>
                </dl>
            ) : (
                <p role="status">No se encontraron datos de perfil. Cierra sesión e inicia sesión de nuevo.</p>
            )}
        </section>
    );
}