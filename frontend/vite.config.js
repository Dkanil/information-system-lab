import { defineConfig, loadEnv } from "vite";

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), "");
  const frontendPort = Number(env.FRONTEND_PORT || "5173");
  const proxy = {
    "/graphql": `http://127.0.0.1:${env.BACKEND_PORT || "8080"}`,
    "/graphiql": `http://127.0.0.1:${env.BACKEND_PORT || "8080"}`,
    "/docs": `http://127.0.0.1:${env.BACKEND_PORT || "8080"}`,
    "/api": `http://127.0.0.1:${env.BACKEND_PORT || "8080"}`,
  };

  return {
    server: { port: frontendPort, strictPort: true, proxy },
    preview: { port: frontendPort, strictPort: true, proxy },
  };
});
