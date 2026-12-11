import { useState } from "react";
import api, { getApiErrorMessage } from "../api/client";
import GameCard from "../components/GameCard";

const PLATFORM_GROUPS = [
    {
        label: "Ordenador y portátil",
        options: [
            ["PC", "PC (Windows)"],
            ["Steam Deck", "Steam Deck"],
            ["macOS", "macOS"],
            ["Linux", "Linux"],
        ],
    },
    {
        label: "PlayStation",
        options: [
            ["PlayStation 5", "PlayStation 5"],
            ["PlayStation 4", "PlayStation 4"],
            ["PlayStation 3", "PlayStation 3"],
            ["PlayStation 2", "PlayStation 2"],
            ["PlayStation", "PlayStation (PS1)"],
            ["PS VR2", "PlayStation VR2"],
        ],
    },
    {
        label: "Xbox",
        options: [
            ["Xbox Series X|S", "Xbox Series X|S"],
            ["Xbox One", "Xbox One"],
            ["Xbox 360", "Xbox 360"],
            ["Xbox", "Xbox original"],
        ],
    },
    {
        label: "Nintendo",
        options: [
            ["Nintendo Switch 2", "Nintendo Switch 2"],
            ["Nintendo Switch", "Nintendo Switch"],
            ["Wii U", "Wii U"],
            ["Wii", "Wii"],
            ["Nintendo 3DS", "Nintendo 3DS"],
            ["Nintendo DS", "Nintendo DS"],
            ["Game Boy Advance", "Game Boy Advance"],
            ["Nintendo 64", "Nintendo 64"],
            ["GameCube", "GameCube"],
            ["SNES", "Super Nintendo (SNES)"],
            ["NES", "Nintendo (NES)"],
        ],
    },
    {
        label: "Móvil, realidad virtual y otros",
        options: [
            ["Android", "Android"],
            ["iOS", "iPhone / iPad (iOS)"],
            ["Meta Quest", "Meta Quest"],
            ["Realidad virtual", "Realidad virtual (otra)"],
            ["Arcade", "Arcade / recreativa"],
        ],
    },
];

const MOOD_GROUPS = [
    {
        label: "Ritmo y energía",
        options: [
            "Relajado y acogedor",
            "Tranquilo y contemplativo",
            "Alegre y optimista",
            "Intenso y lleno de acción",
            "Desafiante y difícil",
            "Competitivo y emocionante",
            "Caótico y divertido",
            "Corto y ligero",
        ],
    },
    {
        label: "Sensaciones",
        options: [
            "Con humor",
            "Nostálgico",
            "Misterioso y de suspense",
            "Aterrador",
            "Emotivo",
            "Inspirador",
            "Tenso y de supervivencia",
            "Mágico y fantástico",
            "Ciencia ficción",
        ],
    },
    {
        label: "Forma de jugar",
        options: [
            "Explorar y descubrir",
            "Sumergirme en una buena historia",
            "Resolver puzles y usar la lógica",
            "Planear estrategias",
            "Crear y construir",
            "Jugar en equipo o cooperar",
            "Jugar en solitario",
            "Competir con otras personas",
            "Disfrutar de música y ritmo",
            "Perderme en un mundo abierto",
        ],
    },
];

const SOURCE_LABELS = {
    gemini: "Gemini",
    vercel: "Vercel AI Gateway",
    local: "modo local",
};

export default function Assistant() {
    const [tiempo, setTiempo] = useState(60);
    const [plataforma, setPlataforma] = useState("");
    const [animo, setAnimo] = useState("");
    const [resultados, setResultados] = useState([]);
    const [aviso, setAviso] = useState("");
    const [fuente, setFuente] = useState("");
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    async function recomendar(e) {
        e.preventDefault();
        setLoading(true);
        setError("");
        setAviso("");
        setFuente("");
        setResultados([]);
        try {
            const { data } = await api.post("/recomendaciones", { tiempo, plataforma, animo });
            setResultados(data.recomendaciones || []);
            setAviso(data.advertencia || "");
            setFuente(data.fuente || (data.advertencia ? "local" : "gemini"));
        } catch (requestError) {
            setError(getApiErrorMessage(requestError, "No se pudieron cargar las recomendaciones."));
        } finally {
            setLoading(false);
        }
    }

    return (
        <div>
            <h1>Asistente de recomendaciones</h1>
            <p>
                Combina juegos pendientes de tu biblioteca con títulos del catálogo que todavía no tienes.
                Usa Gemini si está configurado, con Vercel AI Gateway como respaldo; si no,
                te muestra recomendaciones locales.
            </p>
            <p>
                La plataforma y el ánimo se comprueban con metadatos del catálogo. Si faltan,
                se mostrará un aviso en vez de recomendar juegos sin verificar.
            </p>
            <form onSubmit={recomendar} style={{ display: "grid", gap: 8, maxWidth: 400 }} aria-busy={loading}>
                <label htmlFor="recommendation-time">
                    Tiempo disponible (min)
                    <input
                        id="recommendation-time"
                        type="number"
                        min="5"
                        max="600"
                        required
                        value={tiempo}
                        onChange={(e) => setTiempo(+e.target.value)}
                    />
                </label>
                <label htmlFor="recommendation-platform">
                    Plataforma
                    <select
                        id="recommendation-platform"
                        value={plataforma}
                        onChange={(e) => setPlataforma(e.target.value)}
                    >
                        <option value="">Cualquier plataforma</option>
                        {PLATFORM_GROUPS.map((group) => (
                            <optgroup key={group.label} label={group.label}>
                                {group.options.map(([value, label]) => (
                                    <option key={value} value={value}>{label}</option>
                                ))}
                            </optgroup>
                        ))}
                    </select>
                </label>
                <label htmlFor="recommendation-mood">
                    Ánimo
                    <select
                        id="recommendation-mood"
                        value={animo}
                        onChange={(e) => setAnimo(e.target.value)}
                    >
                        <option value="">Cualquier ánimo</option>
                        {MOOD_GROUPS.map((group) => (
                            <optgroup key={group.label} label={group.label}>
                                {group.options.map((option) => (
                                    <option key={option} value={option}>{option}</option>
                                ))}
                            </optgroup>
                        ))}
                    </select>
                </label>
                <button type="submit" disabled={loading}>
                    {loading ? "Buscando recomendaciones…" : "Recomiéndame"}
                </button>
            </form>

            {error && <p className="alert alert--error" role="alert" aria-live="assertive">{error}</p>}
            {aviso && <p role="status" aria-live="polite">{aviso}</p>}
            {fuente && (
                <p role="status" aria-live="polite">
                    Fuente: {SOURCE_LABELS[fuente] || "modo local"}
                </p>
            )}

            <div
                style={{ display: "flex", flexWrap: "wrap", gap: 12, marginTop: 16 }}
                aria-live="polite"
                aria-busy={loading}
            >
                {resultados.map((r) => (
                    <div key={r.juego.id}>
                        <GameCard juego={r.juego} motivo={r.motivo} compact={!r.enBiblioteca} />
                        <p style={{ fontSize: 13, maxWidth: 180 }}>
                            <strong>{r.enBiblioteca ? "De tu biblioteca" : "Aún no lo tienes"}</strong>
                        </p>
                    </div>
                ))}
            </div>
        </div>
    );
}