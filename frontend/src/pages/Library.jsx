import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import api, { getApiErrorMessage } from "../api/client";
import GameCard from "../components/GameCard";

const ESTADOS = ["pendiente", "jugando", "completado", "abandonado"];
const ITEMS_POR_CARGA = 12;

export default function Library() {
    const [items, setItems] = useState([]);
    const [page, setPage] = useState(0);
    const [hasNext, setHasNext] = useState(false);
    const [estado, setEstado] = useState("");
    const [orden, setOrden] = useState("fecha");
    const [drafts, setDrafts] = useState({});
    const [savingId, setSavingId] = useState(null);
    const [refreshKey, setRefreshKey] = useState(0);
    const [loading, setLoading] = useState(true);
    const [addingPopular, setAddingPopular] = useState(false);
    const [exporting, setExporting] = useState(false);
    const [notice, setNotice] = useState("");
    const [error, setError] = useState("");
    const itemsOrdenados = [...items].sort((a, b) => {
        if (orden === "nombre") return (a.juego.nombre || "").localeCompare(b.juego.nombre || "");
        return new Date(b.fechaAnadido || 0) - new Date(a.fechaAnadido || 0);
    });

    useEffect(() => {
        let active = true;
        api
            .get("/biblioteca/pagina", {
                params: { ...(estado ? { estado } : {}), page: 0, size: ITEMS_POR_CARGA },
            })
            .then(({ data }) => {
                if (!active) return;
                setItems(data.content);
                setPage(data.page);
                setHasNext(data.hasNext);
            })
            .catch((requestError) => {
                if (active) setError(getApiErrorMessage(requestError, "No se pudo cargar la biblioteca."));
            })
            .finally(() => {
                if (active) setLoading(false);
            });
        return () => {
            active = false;
        };
    }, [estado, refreshKey]);

    async function cargarMas() {
        if (loading || !hasNext) return;
        setLoading(true);
        setError("");
        try {
            const { data } = await api.get("/biblioteca/pagina", {
                params: { ...(estado ? { estado } : {}), page: page + 1, size: ITEMS_POR_CARGA },
            });
            setItems((current) => [...current, ...data.content]);
            setPage(data.page);
            setHasNext(data.hasNext);
        } catch (requestError) {
            setError(getApiErrorMessage(requestError, "No se pudieron cargar más juegos."));
        } finally {
            setLoading(false);
        }
    }

    async function anadirPopulares() {
        setAddingPopular(true);
        setLoading(true);
        setNotice("");
        setError("");
        try {
            const response = await api.post("/biblioteca/populares");
            const { anadidos, yaExistentes } = response.data;
            setNotice(`Añadidos: ${anadidos}. Ya estaban en tu biblioteca: ${yaExistentes}.`);
            setPage(0);
            setRefreshKey((key) => key + 1);
        } catch (requestError) {
            setError(getApiErrorMessage(requestError, "No se pudieron añadir los juegos populares."));
        } finally {
            setAddingPopular(false);
        }
    }

    async function exportarCsv() {
        setExporting(true);
        setError("");
        try {
            const { data } = await api.get("/biblioteca/exportar", { responseType: "blob" });
            const url = window.URL.createObjectURL(data);
            const link = document.createElement("a");
            link.href = url;
            link.download = "ludexandria-biblioteca.csv";
            document.body.appendChild(link);
            link.click();
            link.remove();
            window.URL.revokeObjectURL(url);
        } catch (requestError) {
            setError(getApiErrorMessage(requestError, "No se pudo exportar la biblioteca."));
        } finally {
            setExporting(false);
        }
    }

    async function guardarCambios(item, event) {
        event.preventDefault();
        const draft = drafts[item.id] || {};
        setSavingId(item.id);
        setNotice("");
        setError("");
        try {
            const { data } = await api.put(`/biblioteca/${item.id}`, {
                idJuego: item.idJuego,
                estado: draft.estado ?? item.estado,
                notaPersonal: draft.nota === undefined
                    ? item.notaPersonal
                    : draft.nota === "" ? null : Number(draft.nota),
                horasJugadas: draft.horas === undefined
                    ? item.horasJugadas ?? 0
                    : Number(draft.horas),
            });
            setItems((current) => current.map((entry) => entry.id === item.id ? data : entry));
            setDrafts((current) => {
                const next = { ...current };
                delete next[item.id];
                return next;
            });
            setNotice(`Se actualizaron los datos de ${item.juego.nombre}.`);
        } catch (requestError) {
            setError(getApiErrorMessage(requestError, "No se pudo actualizar este juego."));
        } finally {
            setSavingId(null);
        }
    }

    return (
        <section aria-labelledby="library-title">
            <h1 id="library-title">Mi biblioteca</h1>
            <div style={{ display: "flex", flexWrap: "wrap", gap: 8 }}>
                <Link className="btn btn--ghost" to="/importar">Importar CSV</Link>
                <button type="button" onClick={exportarCsv} disabled={exporting}>
                    {exporting ? "Exportando…" : "Exportar biblioteca a CSV"}
                </button>
                <button type="button" onClick={anadirPopulares} disabled={addingPopular}>
                    {addingPopular ? "Añadiendo…" : "Añadir selección popular (50 juegos)"}
                </button>
            </div>
            {notice && <p role="status">{notice}</p>}
            {error && <p role="alert">{error}</p>}
            <label htmlFor="library-status">Filtrar por estado</label>
            <select id="library-status" value={estado} onChange={(e) => {
                setEstado(e.target.value);
                setPage(0);
                setItems([]);
                setLoading(true);
                setError("");
            }}>
                <option value="">Todos</option>
                {ESTADOS.map((e) => (
                    <option key={e} value={e}>{e}</option>
                ))}
            </select>
            <label htmlFor="library-sort">Orden de los juegos cargados</label>
            <select id="library-sort" value={orden} onChange={(e) => setOrden(e.target.value)}>
                <option value="fecha">Fecha añadida (más reciente)</option>
                <option value="nombre">Nombre (A–Z)</option>
            </select>

            {loading && page === 0 && <p role="status">Cargando biblioteca…</p>}
            <div style={{ display: "flex", flexWrap: "wrap", gap: 12, marginTop: 16 }} aria-busy={loading}>
                {itemsOrdenados.map((item) => (
                    <div key={item.id}>
                        <GameCard juego={item.juego} bibliotecaItem={item}>
                            <form onSubmit={(event) => guardarCambios(item, event)}>
                                <label>
                                    Estado
                                    <select
                                        value={drafts[item.id]?.estado ?? item.estado}
                                        onChange={(event) => setDrafts((current) => ({
                                            ...current,
                                            [item.id]: { ...current[item.id], estado: event.target.value },
                                        }))}
                                    >
                                        {ESTADOS.map((value) => <option key={value} value={value}>{value}</option>)}
                                    </select>
                                </label>
                                <label>
                                    Nota (0–10)
                                    <input
                                        type="number"
                                        min="0"
                                        max="10"
                                        step="0.1"
                                        value={drafts[item.id]?.nota ?? item.notaPersonal ?? ""}
                                        onChange={(event) => setDrafts((current) => ({
                                            ...current,
                                            [item.id]: { ...current[item.id], nota: event.target.value },
                                        }))}
                                    />
                                </label>
                                <label>
                                    Horas jugadas
                                    <input
                                        type="number"
                                        min="0"
                                        step="0.1"
                                        value={drafts[item.id]?.horas ?? item.horasJugadas ?? 0}
                                        onChange={(event) => setDrafts((current) => ({
                                            ...current,
                                            [item.id]: { ...current[item.id], horas: event.target.value },
                                        }))}
                                    />
                                </label>
                                <button type="submit" disabled={savingId === item.id}>
                                    {savingId === item.id ? "Guardando…" : "Guardar cambios"}
                                </button>
                            </form>
                        </GameCard>
                    </div>
                ))}
            </div>
            {!loading && items.length === 0 && !error && (
                <div role="status">
                    <p>{estado ? "No hay juegos con ese estado." : "Tu biblioteca está vacía."}</p>
                    <p>
                        <Link to="/buscar">Busca juegos</Link> o <Link to="/importar">importa un CSV</Link>
                        {estado && <> · <button type="button" onClick={() => setEstado("")}>Ver todos</button></>}
                    </p>
                </div>
            )}
            {hasNext && (
                <button
                    type="button"
                    onClick={cargarMas}
                    disabled={loading}
                >
                    {loading ? "Cargando…" : "Mostrar más juegos"}
                </button>
            )}
        </section>
    );
}
