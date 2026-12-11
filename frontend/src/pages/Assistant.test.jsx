import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import api from "../api/client";
import Assistant from "./Assistant";

vi.mock("../api/client", () => ({
    default: { post: vi.fn() },
    getApiErrorMessage: (_error, fallback) => fallback,
}));

describe("Assistant", () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it("muestra recomendaciones y avisos del backend", async () => {
        api.post.mockResolvedValue({
            data: {
                recomendaciones: [{
                    juego: { id: 1, nombre: "Hollow Knight" },
                    motivo: "Una aventura que encaja con tu ánimo.",
                    enBiblioteca: false,
                }],
                advertencia: "Gemini no está configurado; se muestran recomendaciones locales.",
            },
        });
        render(<MemoryRouter><Assistant /></MemoryRouter>);

        fireEvent.change(screen.getByLabelText("Plataforma"), {
            target: { value: "Nintendo Switch" },
        });
        fireEvent.change(screen.getByLabelText("Ánimo"), {
            target: { value: "Relajado y acogedor" },
        });
        fireEvent.click(screen.getByRole("button", { name: "Recomiéndame" }));

        expect(await screen.findByText("Hollow Knight")).toBeInTheDocument();
        expect(api.post).toHaveBeenCalledWith("/recomendaciones", {
            tiempo: 60,
            plataforma: "Nintendo Switch",
            animo: "Relajado y acogedor",
        });
        expect(screen.getByText("Aún no lo tienes")).toBeInTheDocument();
        expect(screen.getByText("Hollow Knight").closest(".game-card"))
            .toHaveStyle({ width: "140px" });
        const reason = screen.getByText("Una aventura que encaja con tu ánimo.");
        expect(reason.closest(".game-card")).toContainElement(
            screen.getByText("Razón para escoger"),
        );
        expect(screen.getByText("Aún no lo tienes").closest(".game-card")).toBeNull();
        expect(screen.getAllByRole("status")[0]).toHaveTextContent(
            "Gemini no está configurado; se muestran recomendaciones locales.",
        );
        expect(screen.getByText("Fuente: modo local")).toBeInTheDocument();
    });

    it("distingue recomendaciones que ya están en la biblioteca", async () => {
        api.post.mockResolvedValue({
            data: {
                recomendaciones: [{
                    juego: { id: 2, nombre: "Hades" },
                    motivo: "Lo tienes en curso.",
                    enBiblioteca: true,
                }],
                fuente: "gemini",
            },
        });
        render(<MemoryRouter><Assistant /></MemoryRouter>);

        fireEvent.click(screen.getByRole("button", { name: "Recomiéndame" }));

        expect(await screen.findByText("De tu biblioteca")).toBeInTheDocument();
        expect(screen.getByText("Fuente: Gemini")).toBeInTheDocument();
        expect(screen.getByText("Hades").closest(".game-card"))
            .toHaveStyle({ width: "180px" });
    });
});
