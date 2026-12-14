const configuredApiBase = window.COWORKHUB_API_URL || "";

export const API_BASE_URL = configuredApiBase.replace(/\/$/, "");
