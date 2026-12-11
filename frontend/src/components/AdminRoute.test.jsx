import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it } from "vitest";
import AdminRoute from "./AdminRoute";

function renderAdminRoute() {
    return render(
        <MemoryRouter initialEntries={["/admin"]}>
            <Routes>
                <Route path="/admin" element={<AdminRoute><h1>Panel admin</h1></AdminRoute>} />
                <Route path="/" element={<h1>Inicio</h1>} />
                <Route path="/login" element={<h1>Iniciar sesión</h1>} />
            </Routes>
        </MemoryRouter>,
    );
}

describe("AdminRoute", () => {
    beforeEach(() => {
        localStorage.clear();
    });

    it("redirige a login si no hay sesión", () => {
        renderAdminRoute();

        expect(screen.getByRole("heading", { name: "Iniciar sesión" })).toBeInTheDocument();
    });

    it("redirige a inicio si el usuario no tiene rol ADMIN", () => {
        localStorage.setItem("token", "token");
        localStorage.setItem("user", JSON.stringify({ rol: "USER" }));

        renderAdminRoute();

        expect(screen.getByRole("heading", { name: "Inicio" })).toBeInTheDocument();
    });

    it("trata los datos de usuario malformados como una sesión sin rol de administrador", () => {
        localStorage.setItem("token", "token");
        localStorage.setItem("user", "{");

        renderAdminRoute();

        expect(screen.getByRole("heading", { name: "Inicio" })).toBeInTheDocument();
    });

    it("permite el panel sólo al rol ADMIN", () => {
        localStorage.setItem("token", "token");
        localStorage.setItem("user", JSON.stringify({ rol: "ADMIN" }));

        renderAdminRoute();

        expect(screen.getByRole("heading", { name: "Panel admin" })).toBeInTheDocument();
    });
});
