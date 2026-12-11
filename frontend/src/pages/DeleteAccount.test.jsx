import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import api from "../api/client";
import DeleteAccount from "./DeleteAccount";

vi.mock("../api/client", () => ({
    default: { delete: vi.fn() },
    getApiErrorMessage: (error, fallback) => error.response?.data?.message || fallback,
}));

describe("DeleteAccount", () => {
    beforeEach(() => {
        localStorage.clear();
        vi.clearAllMocks();
        // jsdom no implementa <dialog>
        HTMLDialogElement.prototype.showModal = vi.fn();
        HTMLDialogElement.prototype.close = vi.fn();
    });

    function renderPage() {
        return render(<MemoryRouter><DeleteAccount /></MemoryRouter>);
    }

    it("mantiene el botón desactivado hasta escribir ELIMINAR", () => {
        renderPage();
        const button = screen.getByRole("button", { name: "Eliminar mi cuenta" });
        expect(button).toBeDisabled();

        fireEvent.change(screen.getByLabelText("Contraseña actual"), { target: { value: "clave" } });
        fireEvent.change(screen.getByLabelText(/Escribe ELIMINAR/), { target: { value: "ELIMINAR" } });
        expect(button).toBeEnabled();
    });

    it("borra la cuenta y cierra la sesión tras confirmar", async () => {
        localStorage.setItem("token", "jwt");
        localStorage.setItem("user", JSON.stringify({ email: "ana@example.com", nombre: "Ana", rol: "USER" }));
        api.delete.mockResolvedValue({});
        renderPage();

        fireEvent.change(screen.getByLabelText("Contraseña actual"), { target: { value: "clave" } });
        fireEvent.change(screen.getByLabelText(/Escribe ELIMINAR/), { target: { value: "ELIMINAR" } });
        fireEvent.click(screen.getByRole("button", { name: "Eliminar mi cuenta" }));
        expect(HTMLDialogElement.prototype.showModal).toHaveBeenCalled();

        fireEvent.click(screen.getByText("Sí, eliminar"));

        await waitFor(() => expect(api.delete).toHaveBeenCalledWith("/auth/cuenta", {
            data: { password: "clave" },
        }));
        await waitFor(() => expect(localStorage.getItem("token")).toBeNull());
    });

    it("muestra el error si la contraseña es incorrecta", async () => {
        api.delete.mockRejectedValue({ response: { data: { message: "Contraseña incorrecta" } } });
        renderPage();

        fireEvent.change(screen.getByLabelText("Contraseña actual"), { target: { value: "mala" } });
        fireEvent.change(screen.getByLabelText(/Escribe ELIMINAR/), { target: { value: "ELIMINAR" } });
        fireEvent.click(screen.getByRole("button", { name: "Eliminar mi cuenta" }));
        fireEvent.click(screen.getByText("Sí, eliminar"));

        expect(await screen.findByRole("alert")).toHaveTextContent("Contraseña incorrecta");
    });
});
