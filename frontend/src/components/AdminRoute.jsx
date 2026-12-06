import { Navigate } from "react-router-dom";
import { hasAdminRole } from "../auth";

export default function AdminRoute({ children }) {
    if (!localStorage.getItem("token")) {
        return <Navigate to="/login" replace />;
    }
    return hasAdminRole() ? children : <Navigate to="/" replace />;
}
