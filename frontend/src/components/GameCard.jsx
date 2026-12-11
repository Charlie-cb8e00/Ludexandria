import { Link } from "react-router-dom";
import { COVER_PLACEHOLDER } from "../constants/covers";

export default function GameCard({ juego, bibliotecaItem, motivo, children, compact = false }) {
    // Las portadas de RAWG se reducen en las tarjetas; la ficha conserva la imagen completa.
    const portadaTarjeta = juego.urlPortada?.replace("/t_cover_big/", "/t_cover_small/");
    const steamCoverPath = portadaTarjeta?.match(
        /^(https:\/\/[^/]+\/steam\/apps\/\d+)\/library_600x900\.jpg$/,
    )?.[1];
    const portadaAlternativa = steamCoverPath ? `${steamCoverPath}/header.jpg` : null;
    const cardWidth = compact ? 140 : 180;

    const contenido = (
        <>
                <img
                    key={portadaTarjeta || COVER_PLACEHOLDER}
                    src={portadaTarjeta || COVER_PLACEHOLDER}
                    alt={juego.nombre}
                    className="game-card__cover"
                    width={cardWidth}
                    height={Math.round(cardWidth * 4 / 3)}
                    loading={portadaTarjeta ? "lazy" : "eager"}
                    decoding="async"
                    fetchPriority={portadaTarjeta ? "low" : "auto"}
                    referrerPolicy="no-referrer"
                    onError={(event) => {
                        const image = event.currentTarget;
                        if (portadaAlternativa && image.dataset.alternate !== "used") {
                            image.dataset.alternate = "used";
                            image.src = portadaAlternativa;
                            return;
                        }
                        image.onerror = null;
                        image.src = COVER_PLACEHOLDER;
                    }}
                />
                <div className="game-card__body">
                    <strong className="game-card__title">{juego.nombre}</strong>
                    {juego.notaIgdb != null && <p className="game-card__score">★ {juego.notaIgdb}</p>}
                    {motivo && (
                        <div className="game-card__recommendation-reason">
                            <strong>Razón para escoger</strong>
                            <p>{motivo}</p>
                        </div>
                    )}
                    {bibliotecaItem && (
                        <div className="game-card__library-meta">
                            <span><strong>Estado:</strong> {bibliotecaItem.estado}</span>
                            <span><strong>Nota:</strong> {bibliotecaItem.notaPersonal ?? "—"}</span>
                            <span><strong>Horas:</strong> {bibliotecaItem.horasJugadas ?? 0}</span>
                        </div>
                    )}
                </div>
        </>
    );
    const card = (
        <article className="game-card" data-status={bibliotecaItem?.estado} style={{ width: cardWidth }}>
            {children ? (
                <>
                    <Link to={`/juegos/${juego.id}`} className="game-card__link">
                        {contenido}
                    </Link>
                    <div className="game-card__actions">{children}</div>
                </>
            ) : contenido}
        </article>
    );

    return children
        ? card
        : <Link to={`/juegos/${juego.id}`} style={{ textDecoration: "none", color: "inherit" }}>{card}</Link>;
}