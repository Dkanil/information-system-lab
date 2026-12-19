import { defineConfig, loadEnv } from "vite";

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), "");
  const frontendPort = Number(env.FRONTEND_PORT || "5173");
  const backendUrl = `http://127.0.0.1:${env.BACKEND_PORT || "8080"}`;
  const proxy = {
    "/graphql": backendUrl,
    "/graphiql": backendUrl,
    "/docs": backendUrl,
    "/auth": backendUrl,
    "/admin": backendUrl,
    "/imports": backendUrl,
    "/events": backendUrl,
  };

  return {
    server: { port: frontendPort, strictPort: true, proxy },
    preview: { port: frontendPort, strictPort: true, proxy },
  };
});
