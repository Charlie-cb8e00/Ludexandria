import { Navigate } from "react-router-dom";
import { useAuth } from "../context/useAuth";

export default function AdminRoute({ children }) {
    const { token, user } = useAuth();
    if (!token) {
        return <Navigate to="/login" replace />;
    }
    return user?.rol === "ADMIN" ? children : <Navigate to="/" replace />;
}
