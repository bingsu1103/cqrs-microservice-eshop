FROM node:22-bookworm-slim

ENV NODE_ENV=production HOSTNAME=0.0.0.0 PORT=3000
WORKDIR /app
COPY --chown=node:node . .
USER 1000:1000
CMD ["node", "apps/storefront-web/server.js"]
