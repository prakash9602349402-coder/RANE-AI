
"use strict";

// R@NE AI - AI Chat System

const RANE_AI = {
    name: "R@NE AI",
    version: "2.1.0",
    status: "ready",
    conversation: [],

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

        const main = document.querySelector("main.container");

        if (!main) {
            this.updateStatus("Chat पैनल बनाने में समस्या हुई।");
            return;
        }

        main.appendChild(panel);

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

    renderMarkdown(container, markdown) {
        container.replaceChildren();

        const lines = String(markdown).split("\n");
        let list = null;
        let listType = null;

        const closeList = () => {
            list = null;
            listType = null;
        };

        const renderInline = (element, text) => {
            const pattern =
                /(\*\*[^*]+\*\*|__[^_]+__|`[^`]+`|\*[^*\n]+\*|_[^_\n]+_)/g;

            let lastIndex = 0;
            let match;

            while ((match = pattern.exec(text)) !== null) {
                if (match.index > lastIndex) {
                    element.appendChild(
                        document.createTextNode(
                            text.slice(lastIndex, match.index)
                        )
                    );
                }

                const token = match[0];
                let node;

                if (
                    token.startsWith("**") ||
                    token.startsWith("__")
                ) {
                    node = document.createElement("strong");
                    node.textContent = token.slice(2, -2);
                } else if (token.startsWith("`")) {
                    node = document.createElement("code");
                    node.textContent = token.slice(1, -1);
                } else {
                    node = document.createElement("em");
                    node.textContent = token.slice(1, -1);
                }

                element.appendChild(node);
                lastIndex = pattern.lastIndex;
            }

            if (lastIndex < text.length) {
                element.appendChild(
                    document.createTextNode(text.slice(lastIndex))
                );
            }
        };

        for (const line of lines) {
            const heading = line.match(/^(#{1,3})\s+(.+)$/);

            if (heading) {
                closeList();

                const element = document.createElement(
                    "h" + heading[1].length
                );

                element.style.color = "#00eaff";
                renderInline(element, heading[2]);
                container.appendChild(element);
                continue;
            }

            const unordered = line.match(/^\s*[-*+]\s+(.+)$/);
            const ordered = line.match(/^\s*\d+\.\s+(.+)$/);

            if (unordered || ordered) {
                const type = unordered ? "ul" : "ol";

                if (listType !== type) {
                    closeList();
                    list = document.createElement(type);
                    list.style.paddingLeft = "25px";
                    container.appendChild(list);
                    listType = type;
                }

                const item = document.createElement("li");
                renderInline(item, (unordered || ordered)[1]);
                list.appendChild(item);
                continue;
            }

            closeList();

            if (!line.trim()) continue;

            const paragraph = document.createElement("p");
            paragraph.style.margin = "6px 0";
            renderInline(paragraph, line);
            container.appendChild(paragraph);
        }
    },

    async sendMessage() {
        const input = document.getElementById("chatInput");
        const button = document.getElementById("sendButton");

        const message = input.value.trim();
        if (!message || button.disabled) return;

        this.addMessage("आप", message);

        this.conversation.push({
            role: "user",
            content: message
        });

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
                            content: "आप R@NE AI हैं। हमेशा विनम्रता से उत्तर दें।"
                        },
                        ...this.conversation.slice(-18)
                    ]
                })
            });

            const data = await response.json();

            if (!response.ok || !data.success) {
                throw new Error(
                    data.error || "AI सेवा में समस्या है।"
                );
            }

            if (
                typeof data.reply !== "string" ||
                !data.reply.trim()
            ) {
                throw new Error("AI से खाली जवाब मिला।");
            }

            this.conversation.push({
                role: "assistant",
                content: data.reply
            });

            this.conversation = this.conversation.slice(-18);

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
        if (!box) return;

        const item = document.createElement("div");
        item.style.cssText = "margin-bottom:14px;line-height:1.6;";

        const title = document.createElement("strong");
        title.style.color =
            sender === "आप" ? "#00eaff" : "#7dffb3";
        title.textContent = sender + ": ";

        const content = document.createElement("div");
        content.style.marginTop = "4px";

        if (sender === "R@NE AI") {
            this.renderMarkdown(content, message);
        } else {
            content.textContent = message;
        }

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

            
