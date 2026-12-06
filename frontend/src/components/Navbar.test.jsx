import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it } from "vitest";
import Navbar from "./Navbar";

function renderNavbar(role) {
    localStorage.setItem("token", "token");
    localStorage.setItem("user", JSON.stringify({ rol: role }));
    return render(
        <MemoryRouter>
            <Navbar />
        </MemoryRouter>,
    );
}

describe("Navbar", () => {
    beforeEach(() => {
        localStorage.clear();
        localStorage.setItem("ludexandria-theme", "light");
    });

    it("muestra el enlace de administración sólo a administradores", () => {
        const { rerender } = renderNavbar("USER");

        expect(screen.queryByRole("link", { name: "Administración" })).not.toBeInTheDocument();

        localStorage.setItem("user", JSON.stringify({ rol: "ADMIN" }));
        rerender(
            <MemoryRouter>
                <Navbar />
            </MemoryRouter>,
        );

        expect(screen.getByRole("link", { name: "Administración" })).toBeInTheDocument();
    });

    it("expone el estado del menú móvil y lo cierra al navegar", () => {
        renderNavbar("USER");

        const toggle = screen.getByRole("button", { name: "Abrir navegación" });
        fireEvent.click(toggle);

        expect(toggle).toHaveAttribute("aria-expanded", "true");
        expect(screen.getByRole("navigation", { name: "Navegación principal" }))
            .toContainElement(screen.getByRole("link", { name: "Biblioteca" }));

        fireEvent.click(screen.getByRole("link", { name: "Biblioteca" }));

        expect(screen.getByRole("button", { name: "Abrir navegación" }))
            .toHaveAttribute("aria-expanded", "false");
    });
});
