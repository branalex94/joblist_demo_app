/** @type {import('tailwindcss').Config} */
module.exports = {
  content: [
    "./src/**/*.{html,ts}",
  ],
  theme: {
    extend: {
      colors: {
        primary: {
          DEFAULT: "var(--color-primary)",
          dark: "var(--color-primary-dark)",
          light: "var(--color-primary-light)",
        },

        accent: "var(--color-accent)",
        info: "var(--color-info)",

        background: "var(--color-background)",
        surface: "var(--color-surface)",

        text: {
          DEFAULT: "var(--color-text)",
          muted: "var(--color-text-muted)",
        },

        border: "var(--color-border)",

        success: "var(--color-success)",
        warning: "var(--color-warning)",
        danger: "var(--color-danger)",
      },
    },
  },
  plugins: []
}

