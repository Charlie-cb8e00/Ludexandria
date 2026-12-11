export function hasAdminRole() {
    const storedUser = localStorage.getItem("user");
    if (!storedUser) return false;

    try {
        const user = JSON.parse(storedUser);
        return user !== null && typeof user === "object" && user.rol === "ADMIN";
    } catch (error) {
        if (error instanceof SyntaxError) return false;
        throw error;
    }
}
