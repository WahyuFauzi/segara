import { defineConfig } from "vite";
import solid from "vite-plugin-solid";

export default defineConfig({
  plugins: [solid()],
  server: {
    port: 5173,
    proxy: {
      "/v1": "http://localhost:8080",
      "/actuator": "http://localhost:8080"
    }
  }
});
