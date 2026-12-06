import { useState } from "react";
import { Link, NavLink, useNavigate } from "react-router-dom";
import profileIcon from "../assets/profile-icon.png";
import ThemeSelector from "./ThemeSelector";
import { hasAdminRole } from "../auth";

export default function Navbar() {
    const navigate = useNavigate();
    const token = localStorage.getItem("token");
    const [menuOpen, setMenuOpen] = useState(false);
    const isAdmin = token && hasAdminRole();

    function logout() {
        localStorage.removeItem("token");
        localStorage.removeItem("user");
        setMenuOpen(false);
        navigate("/login");
    }

    return (
        <nav className="navbar" aria-label="Navegación principal">
            <Link to="/" className="navbar__brand">Ludexandria</Link>
            {token && (
                <>
                    <button
                        type="button"
                        className="navbar__menu-toggle"
                        aria-label={menuOpen ? "Cerrar navegación" : "Abrir navegación"}
                        aria-expanded={menuOpen}
                        aria-controls="primary-navigation"
                        onClick={() => setMenuOpen((open) => !open)}
                    >
                        <span aria-hidden="true" />
                        <span aria-hidden="true" />
                        <span aria-hidden="true" />
                    </button>
                    <div
                        id="primary-navigation"
                        className={`navbar__links${menuOpen ? " navbar__links--open" : ""}`}
                    >
                        <NavLink end to="/" onClick={() => setMenuOpen(false)}>Inicio</NavLink>
                        <NavLink to="/buscar" onClick={() => setMenuOpen(false)}>Buscar</NavLink>
                        <NavLink to="/biblioteca" onClick={() => setMenuOpen(false)}>Biblioteca</NavLink>
                        <NavLink to="/asistente" onClick={() => setMenuOpen(false)}>Recomendaciones</NavLink>
                        <NavLink to="/importar" onClick={() => setMenuOpen(false)}>Importar CSV</NavLink>
                        {isAdmin && <NavLink to="/admin" onClick={() => setMenuOpen(false)}>Administración</NavLink>}
                    </div>
                </>
            )}
            <div className="navbar__actions">
                <ThemeSelector />
                {token && (
                    <Link
                        to="/perfil"
                        className="navbar__profile"
                        aria-label="Perfil"
                        title="Perfil"
                        style={{ "--icon-mask": `url("${profileIcon}")` }}
                    >
                        <span className="navbar__profile-icon" aria-hidden="true" />
                    </Link>
                )}
                {token && <button className="navbar__logout" onClick={logout}>Salir</button>}
            </div>
        </nav>
    );
}