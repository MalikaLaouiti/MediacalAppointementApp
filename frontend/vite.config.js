// Le proxy envoie les appels API vers la Gateway (pas de CORS à configurer en dev).
const gateway = { target: 'http://localhost:8888', changeOrigin: true };
export default {
  server: {
    port: 5173,
    proxy: Object.fromEntries(
      ['auth', 'doctor', 'appointment', 'notification', 'ai-assistant'].map(s => [`/${s}-service`, gateway])
    )
  }
};
