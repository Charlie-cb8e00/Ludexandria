import { useState } from "react";
import api, { getApiErrorMessage } from "../api/client";
import GameCard from "../components/GameCard";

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
                Usa Gemini si está configurado; si no, te muestra recomendaciones locales.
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
                    <input
                        id="recommendation-platform"
                        value={plataforma}
                        maxLength={80}
                        onChange={(e) => setPlataforma(e.target.value)}
                        placeholder="PC, PS5…"
                    />
                </label>
                <label htmlFor="recommendation-mood">
                    Ánimo
                    <input
                        id="recommendation-mood"
                        value={animo}
                        maxLength={120}
                        onChange={(e) => setAnimo(e.target.value)}
                        placeholder="relajado, intenso…"
                    />
                </label>
                <button type="submit" disabled={loading}>
                    {loading ? "Buscando recomendaciones…" : "Recomiéndame"}
                </button>
            </form>

            {error && <p className="alert alert--error" role="alert" aria-live="assertive">{error}</p>}
            {aviso && <p role="status" aria-live="polite">{aviso}</p>}
            {fuente && (
                <p role="status" aria-live="polite">
                    Fuente: {fuente === "gemini" ? "Gemini" : "modo local"}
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