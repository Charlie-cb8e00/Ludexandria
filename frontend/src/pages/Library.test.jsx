import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import api from "../api/client";
import Library from "./Library";

vi.mock("../api/client", () => ({
    default: { get: vi.fn(), post: vi.fn(), put: vi.fn() },
    getApiErrorMessage: (_error, fallback) => fallback,
}));

vi.mock("../components/GameCard", () => ({
    default: ({ juego, children }) => <article>{juego.nombre}{children}</article>,
}));

afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
});

describe("Library", () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it("carga páginas del servidor y añade resultados al pulsar mostrar más", async () => {
        api.get
            .mockResolvedValueOnce({
                data: {
                    content: [{ id: 1, juego: { nombre: "Hades" } }],
                    page: 0,
                    hasNext: true,
                },
            })
            .mockRejectedValueOnce(new Error("network"))
            .mockResolvedValueOnce({
                data: {
                    content: [{ id: 2, juego: { nombre: "Celeste" } }],
                    page: 1,
                    hasNext: false,
                },
            });
        render(<MemoryRouter><Library /></MemoryRouter>);

        expect(await screen.findByText("Hades")).toBeInTheDocument();
        fireEvent.click(screen.getByRole("button", { name: "Mostrar más juegos" }));

        expect(await screen.findByRole("alert")).toHaveTextContent("No se pudieron cargar más juegos.");
        fireEvent.click(await screen.findByRole("button", { name: "Mostrar más juegos" }));
        expect(await screen.findByText("Celeste")).toBeInTheDocument();
        await waitFor(() => expect(api.get).toHaveBeenLastCalledWith("/biblioteca/pagina", {
            params: { page: 1, size: 12 },
        }));
        expect(screen.queryByRole("button", { name: "Mostrar más juegos" })).not.toBeInTheDocument();
    });

    it("descarga un CSV con toda la biblioteca", async () => {
        const csvBlob = new Blob(["nombre,plataforma,estado,nota,horas"]);
        const createObjectURL = vi.fn(() => "blob:export");
        const revokeObjectURL = vi.fn();
        vi.stubGlobal("URL", { createObjectURL, revokeObjectURL });
        vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(() => {});
        api.get
            .mockResolvedValueOnce({ data: { content: [], page: 0, hasNext: false } })
            .mockResolvedValueOnce({ data: csvBlob });
        render(<MemoryRouter><Library /></MemoryRouter>);

        fireEvent.click(await screen.findByRole("button", { name: "Exportar biblioteca a CSV" }));

        await waitFor(() => expect(api.get).toHaveBeenLastCalledWith(
            "/biblioteca/exportar",
            { responseType: "blob" },
        ));
        expect(createObjectURL).toHaveBeenCalledWith(csvBlob);
        expect(revokeObjectURL).toHaveBeenCalledWith("blob:export");
    });

    it("actualiza estado, nota y horas con el endpoint PUT existente", async () => {
        const entrada = {
            id: 8,
            idJuego: 42,
            estado: "pendiente",
            notaPersonal: null,
            horasJugadas: 0,
            juego: { id: 42, nombre: "Hades" },
        };
        api.get.mockResolvedValueOnce({
            data: { content: [entrada], page: 0, hasNext: false },
        });
        api.put.mockResolvedValueOnce({
            data: { ...entrada, estado: "jugando", notaPersonal: 9, horasJugadas: 2.5 },
        });
        render(<MemoryRouter><Library /></MemoryRouter>);

        await screen.findByText("Hades");
        fireEvent.change(screen.getByLabelText("Estado"), { target: { value: "jugando" } });
        fireEvent.change(screen.getByLabelText("Nota (0–10)"), { target: { value: "9" } });
        fireEvent.change(screen.getByLabelText("Horas jugadas"), { target: { value: "2.5" } });
        fireEvent.submit(screen.getByRole("button", { name: "Guardar cambios" }).closest("form"));

        await waitFor(() => expect(api.put).toHaveBeenCalledWith("/biblioteca/8", {
            idJuego: 42,
            estado: "jugando",
            notaPersonal: 9,
            horasJugadas: 2.5,
        }));
        expect(await screen.findByRole("status")).toHaveTextContent("Se actualizaron los datos de Hades.");
    });
});
