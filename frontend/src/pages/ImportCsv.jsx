import { useState } from "react";
import { Link } from "react-router-dom";
import api, { getApiErrorMessage } from "../api/client";

export default function ImportCsv() {
    const [file, setFile] = useState(null);
    const [loading, setLoading] = useState(false);
    const [result, setResult] = useState(null);
    const [error, setError] = useState("");

    function seleccionarArchivo(event) {
        const selected = event.target.files?.[0] || null;
        setFile(null);
        setResult(null);
        setError("");
        if (!selected) return;
        const tiposAdmitidos = ["text/csv", "application/vnd.ms-excel"];
        if (!selected.name.toLowerCase().endsWith(".csv") || !tiposAdmitidos.includes(selected.type)) {
            setError("Selecciona un archivo CSV con tipo text/csv o application/vnd.ms-excel.");
            event.target.value = "";
            return;
        }
        if (selected.size > 5 * 1024 * 1024) {
            setError("El archivo supera el límite de 5 MB.");
            event.target.value = "";
            return;
        }
        setFile(selected);
    }

    function descargarPlantilla() {
        const blob = new Blob(
            ["nombre,plataforma,estado,nota,horas\r\nHades,PC,pendiente,9,12.5\r\n"],
            { type: "text/csv;charset=utf-8" },
        );
        const url = window.URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = url;
        link.download = "plantilla-ludexandria.csv";
        document.body.appendChild(link);
        link.click();
        link.remove();
        window.URL.revokeObjectURL(url);
    }

    async function importar(event) {
        event.preventDefault();
        if (!file) return;

        const formData = new FormData();
        formData.append("file", file);
        setLoading(true);
        setResult(null);
        setError("");

        try {
            const response = await api.post("/importaciones", formData);
            setResult(response.data);
        } catch (requestError) {
            setError(getApiErrorMessage(requestError, "No se pudo importar el archivo."));
        } finally {
            setLoading(false);
        }
    }

    return (
        <section>
            <h1>Importar CSV</h1>
            <p>Sube un CSV con las columnas nombre, plataforma, estado, nota y horas.</p>
            <button type="button" onClick={descargarPlantilla}>Descargar plantilla CSV</button>
            <form onSubmit={importar}>
                <label htmlFor="csv-file">Archivo CSV</label>
                <input
                    id="csv-file"
                    type="file"
                    accept=".csv,text/csv,application/vnd.ms-excel"
                    required
                    onChange={seleccionarArchivo}
                />
                <button type="submit" disabled={!file || loading}>
                    {loading ? "Importando…" : "Importar CSV"}
                </button>
            </form>

            {error && <p role="alert">{error}</p>}
            {result && (
                <div role="status" aria-live="polite">
                    <p>
                        Importados: {result.importados} · Ya existentes: {result.yaExistentes} ·
                        Fallidos: {result.fallidos}
                    </p>
                    {result.errores?.length > 0 && (
                        <>
                            <h2>Motivos de los fallos</h2>
                            <ul>
                                {result.errores.map((message, index) => <li key={index}>{message}</li>)}
                            </ul>
                        </>
                    )}
                    {result.advertencias?.length > 0 && (
                        <>
                            <h2>Avisos</h2>
                            <ul>
                                {result.advertencias.map((message, index) => <li key={index}>{message}</li>)}
                            </ul>
                        </>
                    )}
                </div>
            )}
            <p><Link to="/biblioteca">Volver a mi biblioteca</Link></p>
        </section>
    );
}