import { existsSync } from "node:fs";
import { resolve } from "node:path";
import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";
import { COVER_PLACEHOLDER } from "../constants/covers";
import GameCard from "./GameCard";

const placeholderPath = resolve("public", "cover-placeholder.svg");

describe("GameCard", () => {
    it("muestra inmediatamente la imagen de relleno si el juego no tiene portada", () => {
        render(
            <MemoryRouter>
                <GameCard juego={{ id: 1, nombre: "Juego sin portada" }} />
            </MemoryRouter>,
        );

        expect(screen.getByRole("img", { name: "Juego sin portada" }))
            .toHaveAttribute("src", COVER_PLACEHOLDER);
        expect(existsSync(placeholderPath)).toBe(true);
    });

    it("deja que el navegador priorice las portadas visibles", () => {
        render(
            <MemoryRouter>
                <GameCard juego={{
                    id: 5,
                    nombre: "Juego con portada",
                    urlPortada: "https://images.example.test/t_cover_big/123.jpg",
                }} />
            </MemoryRouter>,
        );

        const cover = screen.getByRole("img", { name: "Juego con portada" });
        expect(cover).toHaveAttribute("loading", "lazy");
        expect(cover).toHaveAttribute("fetchpriority", "auto");
    });

    it("cambia a la imagen de relleno cuando falla la portada remota", () => {
        render(
            <MemoryRouter>
                <GameCard juego={{
                    id: 2,
                    nombre: "Portada rota",
                    urlPortada: "https://images.example.test/t_cover_big/123.jpg",
                }} />
            </MemoryRouter>,
        );

        const cover = screen.getByRole("img", { name: "Portada rota" });
        fireEvent.error(cover);

        expect(cover).toHaveAttribute("src", COVER_PLACEHOLDER);
    });

    it("muestra la razón de recomendación dentro de la tarjeta", () => {
        render(
            <MemoryRouter>
                <GameCard
                    juego={{ id: 3, nombre: "Juego recomendado" }}
                    motivo="Encaja con el tiempo disponible."
                />
            </MemoryRouter>,
        );

        const reason = screen.getByText("Encaja con el tiempo disponible.");
        const card = reason.closest(".game-card");

        expect(card).toContainElement(screen.getByText("Razón para escoger"));
        expect(card).toContainElement(reason);
    });

    it("renderiza los controles proporcionados dentro de la tarjeta y fuera del enlace", () => {
        render(
            <MemoryRouter>
                <GameCard juego={{ id: 4, nombre: "Juego editable" }}>
                    <button type="button">Editar</button>
                </GameCard>
            </MemoryRouter>,
        );

        const card = screen.getByRole("button", { name: "Editar" }).closest(".game-card");
        expect(card).toContainElement(screen.getByRole("button", { name: "Editar" }));
        expect(screen.getByRole("link", { name: /Juego editable/ }))
            .not.toContainElement(screen.getByRole("button", { name: "Editar" }));
    });
});
