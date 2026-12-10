
"use strict";

// R@NE AI - AI Chat System

const RANE_AI = {
    name: "R@NE AI",
    version: "2.0.0",
    status: "ready",

    initialize() {
        this.updateStatus("R@NE AI तैयार है।");
    },

    updateStatus(message) {
        const element = document.getElementById("status");
        if (element) element.textContent = message;
    },

    start() {
        this.status = "active";
        this.updateStatus("नमस्कार! R@NE AI सक्रिय है।");

        const button = document.getElementById("startButton");
        if (button) {
            button.textContent = "सक्रिय";
            button.disabled = true;
        }

        this.createChat();
    },

    createChat() {
        if (document.getElementById("chatPanel")) return;

        const panel = document.createElement("section");
        panel.id = "chatPanel";
        panel.style.cssText = `
            width:100%; max-width:600px; margin:25px auto;
            padding:16px; background:#101a2b;
            border:1px solid #00eaff; border-radius:16px;
            color:white; text-align:left;
        `;

        panel.innerHTML = `
            <h3 style="color:#00eaff;margin-bottom:12px">
                R@NE AI Chat
            </h3>

            <div id="chatMessages" style="
                min-height:180px; max-height:350px;
                overflow-y:auto; padding:10px;
                background:#080d1b; border-radius:10px;
                margin-bottom:12px;
            ">
                <p>नमस्कार! मैं R@NE AI हूँ। आपकी क्या सहायता कर सकता हूँ?</p>
            </div>

            <textarea id="chatInput" placeholder="अपना संदेश लिखिए..."
                style="width:100%;min-height:65px;padding:12px;
                border-radius:8px;border:1px solid #00eaff;
                background:#080d1b;color:white;font-size:16px">
            </textarea>

            <button id="sendButton" style="
                width:100%;padding:13px;margin-top:10px;
                border:0;border-radius:25px;
                background:#00eaff;color:#050914;
                font-weight:bold;font-size:16px">
                संदेश भेजें
            </button>
        `;

        document.querySelector("main.container").appendChild(panel);

        document.getElementById("sendButton")
            .addEventListener("click", () => this.sendMessage());

        document.getElementById("chatInput")
            .addEventListener("keydown", event => {
                if (event.key === "Enter" && !event.shiftKey) {
                    event.preventDefault();
                    this.sendMessage();
                }
            });
    },

    async sendMessage() {
        const input = document.getElementById("chatInput");
        const button = document.getElementById("sendButton");
        const messagesBox = document.getElementById("chatMessages");

        const message = input.value.trim();
        if (!message) return;

        this.addMessage("आप", message);
        input.value = "";
        button.disabled = true;
        button.textContent = "AI जवाब दे रहा है...";

        try {
            const response = await fetch("/api/chat", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    messages: [
                        {
                            role: "system",
                            content: "आप R@NE AI हैं। हमेशा विनम्रता से हिंदी में उत्तर दें।"
                        },
                        {
                            role: "user",
                            content: message
                        }
                    ]
                })
            });

            const data = await response.json();

            if (!response.ok || !data.success) {
                throw new Error(data.error || "AI सेवा में समस्या है।");
            }

            this.addMessage("R@NE AI", data.reply);
            this.speak(data.reply);

        } catch (error) {
            this.addMessage(
                "सिस्टम",
                "अभी जवाब नहीं मिल पाया: " + error.message
            );
        } finally {
            button.disabled = false;
            button.textContent = "संदेश भेजें";
        }
    },

    addMessage(sender, message) {
        const box = document.getElementById("chatMessages");
        const item = document.createElement("div");

        item.style.cssText = "margin-bottom:14px;line-height:1.6;";

        const title = document.createElement("strong");
        title.style.color = sender === "आप" ? "#00eaff" : "#7dffb3";
        title.textContent = sender + ": ";

        const content = document.createElement("span");
        content.textContent = message;

        item.appendChild(title);
        item.appendChild(content);
        box.appendChild(item);

        box.scrollTop = box.scrollHeight;
    },

    speak(message) {
        if (!("speechSynthesis" in window)) return;

        window.speechSynthesis.cancel();

        const speech = new SpeechSynthesisUtterance(message);
        speech.lang = "hi-IN";
        speech.rate = 1;

        window.speechSynthesis.speak(speech);
    }
};

function startAI() {
    RANE_AI.start();
}

document.addEventListener("DOMContentLoaded", () => {
    RANE_AI.initialize();
});

window.RANE_AI = RANE_AI;
window.startAI = startAI;
