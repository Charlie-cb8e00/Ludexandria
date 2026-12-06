import { useEffect, useState } from "react";
import api, { getApiErrorMessage } from "../api/client";

export default function Admin() {
    const [consumos, setConsumos] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    useEffect(() => {
        let mounted = true;
        api.get("/admin/consumo-ia")
            .then(({ data }) => {
                if (mounted) setConsumos(Array.isArray(data) ? data : []);
            })
            .catch((requestError) => {
                if (mounted) setError(getApiErrorMessage(requestError, "No se pudo cargar el consumo de IA."));
            })
            .finally(() => {
                if (mounted) setLoading(false);
            });
        return () => {
            mounted = false;
        };
    }, []);

    return (
        <section>
            <h1>Administración</h1>
            <h2>Consumo de IA</h2>
            {loading && <p role="status">Cargando consumo…</p>}
            {error && <p role="alert">{error}</p>}
            {!loading && !error && consumos.length === 0 && <p>No hay consumo de IA registrado.</p>}
            {!loading && !error && consumos.length > 0 && (
                <table>
                    <thead>
                        <tr>
                            <th scope="col">Usuario</th>
                            <th scope="col">Fecha</th>
                            <th scope="col">Tokens</th>
                        </tr>
                    </thead>
                    <tbody>
                        {consumos.map((consumo) => (
                            <tr key={`${consumo.idUsuario}-${consumo.fecha}`}>
                                <td>{consumo.email}</td>
                                <td>{consumo.fecha}</td>
                                <td>{consumo.tokens}</td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            )}
        </section>
    );
}