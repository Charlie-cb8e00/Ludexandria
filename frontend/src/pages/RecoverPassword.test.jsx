import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import api from "../api/client";
import RecoverPassword from "./RecoverPassword";

vi.mock("../api/client", () => ({
    default: { post: vi.fn() },
    getApiErrorMessage: (error, fallback) => error.response?.data?.message || fallback,
}));

function renderAt(url) {
    return render(
        <MemoryRouter initialEntries={[url]}>
            <RecoverPassword />
        </MemoryRouter>,
    );
}

describe("RecoverPassword", () => {
    beforeEach(() => vi.clearAllMocks());

    it("pide el email y muestra un aviso genérico", async () => {
        api.post.mockResolvedValue({});
        renderAt("/recuperar-password");

        fireEvent.change(screen.getByLabelText("Email"), { target: { value: "ana@example.com" } });
        fireEvent.click(screen.getByRole("button", { name: "Enviar enlace" }));

        await waitFor(() => expect(api.post).toHaveBeenCalledWith("/auth/recuperar-password", {
            email: "ana@example.com",
        }));
        expect(await screen.findByRole("status")).toHaveTextContent("Si existe una cuenta");
    });

    it("con token valida que las contraseñas coincidan", async () => {
        renderAt("/recuperar-password?token=abc");

        fireEvent.change(screen.getByLabelText("Nueva contraseña"), { target: { value: "clave-segura" } });
        fireEvent.change(screen.getByLabelText("Repite la contraseña"), { target: { value: "otra-clave" } });
        fireEvent.click(screen.getByRole("button", { name: "Cambiar contraseña" }));

        expect(await screen.findByRole("alert")).toHaveTextContent("Las contraseñas no coinciden");
        expect(api.post).not.toHaveBeenCalled();
    });

    it("con token envía la nueva contraseña", async () => {
        api.post.mockResolvedValue({});
        renderAt("/recuperar-password?token=abc");

        fireEvent.change(screen.getByLabelText("Nueva contraseña"), { target: { value: "clave-segura" } });
        fireEvent.change(screen.getByLabelText("Repite la contraseña"), { target: { value: "clave-segura" } });
        fireEvent.click(screen.getByRole("button", { name: "Cambiar contraseña" }));

        await waitFor(() => expect(api.post).toHaveBeenCalledWith("/auth/restablecer-password", {
            token: "abc",
            password: "clave-segura",
        }));
        expect(await screen.findByRole("status")).toHaveTextContent("Contraseña actualizada");
    });
});
