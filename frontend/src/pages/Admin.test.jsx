import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import api from "../api/client";
import Admin from "./Admin";

vi.mock("../api/client", () => ({
    default: { get: vi.fn() },
    getApiErrorMessage: (_error, fallback) => fallback,
}));

describe("Admin", () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it("muestra el consumo de IA devuelto por la API", async () => {
        api.get.mockResolvedValue({
            data: [{ idUsuario: 4, email: "admin@example.com", fecha: "2026-12-06", tokens: 234 }],
        });

        render(<Admin />);

        expect(await screen.findByText("admin@example.com")).toBeInTheDocument();
        expect(screen.getByText("234")).toBeInTheDocument();
        expect(api.get).toHaveBeenCalledWith("/admin/consumo-ia");
    });

    it("expone un mensaje si no se puede cargar el consumo", async () => {
        api.get.mockRejectedValue(new Error("network"));

        render(<Admin />);

        expect(await screen.findByRole("alert")).toHaveTextContent("No se pudo cargar el consumo de IA.");
    });
});
