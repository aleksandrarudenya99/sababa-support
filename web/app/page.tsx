"use client";

import { useChat } from "@ai-sdk/react";
import { useState } from "react";
import { MessageView } from "./components/MessageView";

const EXAMPLES = [
  "Plan a 4-night offsite in April for: Ania (Warsaw, PL passport), João (Lisbon, PT), Nino (Tbilisi, GE), Pavel (Berlin, BY passport). Follow our travel policy.",
  "Pavel has a Belarusian passport and spent Jan 5 – Mar 20 2027 in Schengen. Can he join a Lisbon offsite on Apr 12–16?",
  "What does our policy say about hotels and approvals for offsites?",
];

export default function Page() {
  const { messages, sendMessage, status, stop, error } = useChat();
  const [input, setInput] = useState("");
  const busy = status === "submitted" || status === "streaming";

  const submit = (text: string) => {
    if (!text.trim() || busy) return;
    void sendMessage({ text });
    setInput("");
  };

  return (
    <main className="shell">
      <header className="header">
        <div>
          <h1>Sababa <span>Teams</span></h1>
          <p>Fair meeting points for distributed teams. Demo client: Acme Cloud.</p>
        </div>
        <span className="badge">MCP · Kotlin core</span>
      </header>

      <section className="chat">
        {messages.length === 0 && (
          <div className="empty">
            <p>Try one of these:</p>
            {EXAMPLES.map((e) => (
              <button key={e} className="example" onClick={() => submit(e)}>
                {e}
              </button>
            ))}
          </div>
        )}
        {messages.map((m) => (
          <MessageView key={m.id} message={m} />
        ))}
        {error && <div className="error">Something went wrong: {error.message}</div>}
      </section>

      <form
        className="composer"
        onSubmit={(e) => {
          e.preventDefault();
          submit(input);
        }}
      >
        <input
          value={input}
          onChange={(e) => setInput(e.target.value)}
          placeholder="Who is travelling, from where, for how many nights?"
          aria-label="Message"
        />
        {busy ? (
          <button type="button" onClick={() => stop()}>Stop</button>
        ) : (
          <button type="submit" disabled={!input.trim()}>Send</button>
        )}
      </form>
    </main>
  );
}
