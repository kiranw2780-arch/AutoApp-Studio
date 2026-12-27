package com.example.engine

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Builds a genuine multi-file sample website ZIP in memory so first-time users can
 * test the entire extraction -> auto-bundling -> live preview -> APK/AAB export flow instantly.
 */
object SampleWebAppBuilder {
    fun buildSampleZipBytes(): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            // Intentionally nest inside "my-web-app/dist/" to showcase smart subfolder detection
            putEntry(zos, "my-web-app/dist/index.html", SAMPLE_HTML)
            putEntry(zos, "my-web-app/dist/styles/main.css", SAMPLE_CSS)
            putEntry(zos, "my-web-app/dist/js/app.js", SAMPLE_JS)
            putEntry(zos, "my-web-app/dist/assets/pulse-mark.svg", SAMPLE_SVG)
        }
        return out.toByteArray()
    }

    private fun putEntry(zos: ZipOutputStream, path: String, content: String) {
        val entry = ZipEntry(path)
        zos.putNextEntry(entry)
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private val SAMPLE_SVG = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64" fill="none">
          <rect width="64" height="64" rx="18" fill="#0B2E26"/>
          <path d="M16 34h8l6-14 8 24 6-10h6" stroke="#10B981" stroke-width="4.5" stroke-linecap="round" stroke-linejoin="round"/>
        </svg>
    """.trimIndent()

    private val SAMPLE_CSS = """
        :root {
          --bg: #080d17;
          --card: #121b2c;
          --line: #23324d;
          --accent: #10b981;
          --cyan: #38bdf8;
          --text: #f1f5f9;
          --muted: #94a3b8;
        }
        * { box-sizing: border-box; margin: 0; padding: 0; -webkit-tap-highlight-color: transparent; }
        body {
          font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
          background: radial-gradient(circle at top right, rgba(16,185,129,0.16), transparent 45%), var(--bg);
          color: var(--text);
          min-height: 100vh;
          padding: 20px 18px 36px;
        }
        header {
          display: flex;
          align-items: center;
          justify-content: space-between;
          margin-bottom: 22px;
        }
        .brand { display: flex; align-items: center; gap: 12px; }
        .brand img { width: 42px; height: 42px; border-radius: 12px; }
        .brand h1 { font-size: 18px; font-weight: 700; letter-spacing: -0.3px; }
        .brand p { font-size: 12px; color: var(--muted); }
        .badge {
          background: rgba(16,185,129,0.16);
          color: #6ee7b7;
          border: 1px solid rgba(16,185,129,0.35);
          border-radius: 999px;
          padding: 5px 10px;
          font-size: 11px;
          font-weight: 600;
        }
        .hero {
          background: linear-gradient(145deg, #132238, #0f172a);
          border: 1px solid var(--line);
          border-radius: 20px;
          padding: 20px;
          margin-bottom: 16px;
        }
        .hero-label { font-size: 11px; text-transform: uppercase; letter-spacing: 0.8px; color: var(--cyan); font-weight: 700; }
        .hero-value { font-size: 40px; font-weight: 800; margin: 6px 0; letter-spacing: -1px; }
        .hero-sub { font-size: 13px; color: var(--muted); }
        .progress-track {
          height: 10px;
          background: #1e293b;
          border-radius: 999px;
          margin-top: 14px;
          overflow: hidden;
        }
        .progress-fill {
          height: 100%;
          background: linear-gradient(90deg, var(--accent), var(--cyan));
          border-radius: 999px;
          transition: width 260ms ease;
        }
        .actions {
          display: grid;
          grid-template-columns: 1fr 1fr;
          gap: 10px;
          margin-bottom: 18px;
        }
        button {
          border: none;
          border-radius: 14px;
          padding: 13px 14px;
          font-size: 14px;
          font-weight: 600;
          cursor: pointer;
          transition: transform 120ms ease, opacity 120ms ease;
        }
        button:active { transform: scale(0.97); }
        .btn-primary { background: var(--accent); color: #042117; }
        .btn-secondary { background: var(--card); color: var(--text); border: 1px solid var(--line); }
        .section-title { font-size: 13px; color: var(--muted); font-weight: 600; margin-bottom: 10px; }
        .habit-list { display: flex; flex-direction: column; gap: 10px; }
        .habit {
          background: var(--card);
          border: 1px solid var(--line);
          border-radius: 16px;
          padding: 14px;
          display: flex;
          align-items: center;
          justify-content: space-between;
          gap: 12px;
        }
        .habit.done { border-color: rgba(16,185,129,0.5); background: rgba(11,46,38,0.45); }
        .habit-name { font-size: 14px; font-weight: 600; }
        .habit-meta { font-size: 12px; color: var(--muted); margin-top: 2px; }
        .toggle {
          width: 28px;
          height: 28px;
          border-radius: 50%;
          border: 2px solid #475569;
          display: flex;
          align-items: center;
          justify-content: center;
          font-size: 14px;
          color: transparent;
          flex-shrink: 0;
        }
        .habit.done .toggle {
          background: var(--accent);
          border-color: var(--accent);
          color: #042117;
          font-weight: 800;
        }
        .tip {
          margin-top: 20px;
          text-align: center;
          font-size: 12px;
          color: var(--muted);
        }
    """.trimIndent()

    private val SAMPLE_JS = """
        const habits = [
          { id: 1, title: "Morning hydration", meta: "500ml water • 2 min", done: true },
          { id: 2, title: "Deep focus sprint", meta: "45 min timer • Priority #1", done: true },
          { id: 3, title: "Midday walk", meta: "2,000 steps outdoors", done: false },
          { id: 4, title: "Ship one improvement", meta: "Small daily compound win", done: false }
        ];
        let streak = 14;

        function render() {
          const doneCount = habits.filter(h => h.done).length;
          const pct = Math.round((doneCount / habits.length) * 100);
          document.getElementById("score").textContent = pct + "%";
          document.getElementById("summary").textContent = doneCount + " of " + habits.length + " goals completed today";
          document.getElementById("bar").style.width = pct + "%";
          document.getElementById("streak-badge").textContent = "🔥 " + streak + "d Streak";

          const list = document.getElementById("habit-list");
          list.innerHTML = "";
          habits.forEach(item => {
            const row = document.createElement("div");
            row.className = "habit" + (item.done ? " done" : "");
            row.innerHTML = '<div><div class="habit-name">' + item.title +
              '</div><div class="habit-meta">' + item.meta +
              '</div></div><div class="toggle">' + (item.done ? "✓" : "") + '</div>';
            row.onclick = () => {
              item.done = !item.done;
              render();
            };
            list.appendChild(row);
          });
        }

        document.addEventListener("DOMContentLoaded", () => {
          document.getElementById("add-btn").addEventListener("click", () => {
            const labels = ["Evening stretch", "Read 15 pages", "Zero inbox check", "Plan tomorrow"];
            const next = labels[habits.length % labels.length];
            habits.push({ id: Date.now(), title: next, meta: "Added in live preview", done: false });
            render();
          });
          document.getElementById("reset-btn").addEventListener("click", () => {
            habits.forEach(h => h.done = false);
            render();
          });
          render();
        });
    """.trimIndent()

    private val SAMPLE_HTML = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width, initial-scale=1.0">
          <title>PulseFlow Habit Tracker</title>
          <link rel="stylesheet" href="./styles/main.css">
        </head>
        <body>
          <header>
            <div class="brand">
              <img src="assets/pulse-mark.svg" alt="PulseFlow Logo">
              <div>
                <h1>PulseFlow</h1>
                <p>Sample Mobile Web App</p>
              </div>
            </div>
            <div class="badge" id="streak-badge">🔥 14d Streak</div>
          </header>

          <section class="hero">
            <div class="hero-label">Daily Momentum</div>
            <div class="hero-value" id="score">50%</div>
            <div class="hero-sub" id="summary">2 of 4 goals completed today</div>
            <div class="progress-track">
              <div class="progress-fill" id="bar" style="width: 50%"></div>
            </div>
          </section>

          <div class="actions">
            <button class="btn-primary" id="add-btn">+ Add Goal</button>
            <button class="btn-secondary" id="reset-btn">Reset Day</button>
          </div>

          <div class="section-title">Today's Checklist (Tap to toggle)</div>
          <div class="habit-list" id="habit-list"></div>
          <p class="tip">Auto-bundled from nested folder my-web-app/dist/</p>

          <script src="./js/app.js" defer></script>
        </body>
        </html>
    """.trimIndent()
}
