"use strict";

// R@NE AI - D1 Persistent Chat System

const RANE_AI = {
    name: "R@NE AI",
    version: "3.0.0",
    status: "ready",

    API_URL: "/api",
    userId: null,
    conversationId: null,
    conversation: [],
    conversations: [],
    isLoading: false,

    async initialize() {
        this.updateStatus("R@NE AI तैयार हो रहा है...");
        this.createChat();

        try {
            await this.initializeUser();
            await this.loadConversations();

            if (this.conversations.length > 0) {
                await this.openConversation(
                    this.conversations[0].conversation_id
                );
            } else {
                await this.newChat();
            }

            this.updateStatus("R@NE AI तैयार है।");
        } catch (error) {
            this.updateStatus(
                "डेटाबेस कनेक्शन में समस्या: " + error.message
            );
        }
    },

    updateStatus(message) {
        const element = document.getElementById("status");
        if (element) element.textContent = message;
    },

    async apiRequest(path, options = {}) {
        const response = await fetch(this.API_URL + path, {
            ...options,
            headers: {
                "Content-Type": "application/json",
                ...(options.headers || {})
            }
        });

        const data = await response.json();

        if (!response.ok || data.success === false) {
            throw new Error(
                data.error || "सर्वर से संपर्क नहीं हो पाया।"
            );
        }

        return data;
    },

    async initializeUser() {
        let savedUserId = null;

        try {
            savedUserId = localStorage.getItem("rane_user_id");
        } catch (error) {
            console.warn("Local storage उपलब्ध नहीं है।");
        }

        const data = await this.apiRequest("/users", {
            method: "POST",
            body: JSON.stringify({
                user_id: savedUserId || undefined,
                display_name: "R@NE AI User"
            })
        });

        if (!data.user_id) {
            throw new Error("User ID प्राप्त नहीं हुई।");
        }

        this.userId = data.user_id;

        try {
            localStorage.setItem("rane_user_id", this.userId);
        } catch (error) {
            console.warn("User ID सेव नहीं हो सकी।");
        }
    },

    createChat() {
        if (document.getElementById("chatPanel")) return;

        const panel = document.createElement("section");
        panel.id = "chatPanel";

        panel.style.cssText = `
            width:100%;
            max-width:800px;
            margin:20px auto;
            padding:16px;
            background:#101a2b;
            border:1px solid #00eaff;
            border-radius:16px;
            color:white;
            text-align:left;
            box-sizing:border-box;
        `;

        panel.innerHTML = `
            <div style="
                display:flex;
                justify-content:space-between;
                align-items:center;
                gap:10px;
                flex-wrap:wrap;
                margin-bottom:15px;
            ">
                <h3 style="color:#00eaff;margin:0">
                    R@NE AI Chat
                </h3>

                <button id="newChatButton" type="button">
                    + नया चैट
                </button>
            </div>
<div style="
    width:100%;
    height:420px;
    margin-bottom:15px;
    overflow:hidden;
    border:1px solid #35d6e8;
    border-radius:14px;
">
    <iframe
        id="picassu3D"
        src="/3d/"
        title="PICASSU 3D Avatar"
        style="
            width:100%;
            height:100%;
            border:0;
        "
    ></iframe>
</div>
            <div id="chatHistory" style="
                margin-bottom:14px;
                padding:10px;
                background:#080d1b;
                border-radius:10px;
            ">
                <strong style="color:#00eaff">
                    पुरानी बातचीत
                </strong>
                <div id="conversationList"></div>
            </div>

            <div id="chatMessages" style="
                min-height:180px;
                max-height:400px;
                overflow-y:auto;
                padding:12px;
                background:#080d1b;
                border-radius:10px;
                margin-bottom:12px;
            ">
                <p>नमस्कार! मैं R@NE AI हूँ।</p>
            </div>

            <textarea id="chatInput"
                placeholder="अपना संदेश लिखिए..."
                style="
                    width:100%;
                    min-height:65px;
                    padding:12px;
                    box-sizing:border-box;
                    border-radius:8px;
                    border:1px solid #00eaff;
                    background:#080d1b;
                    color:white;
                    font-size:16px;
                "></textarea>

            <button id="sendButton" type="button" style="
                width:100%;
                padding:13px;
                margin-top:10px;
                border:0;
                border-radius:25px;
                background:#00eaff;
                color:#050914;
                font-weight:bold;
                font-size:16px;
            ">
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

        document.getElementById("newChatButton")
            .addEventListener("click", () => this.newChat());

        document.getElementById("chatInput")
            .addEventListener("keydown", event => {
                if (
                    event.key === "Enter" &&
                    !event.shiftKey
                ) {
                    event.preventDefault();
                    this.sendMessage();
                }
            });
    },
    

    async loadConversations() {
        const data = await this.apiRequest(
            "/conversations?user_id=" +
            encodeURIComponent(this.userId)
        );

        this.conversations = Array.isArray(data.conversations)
            ? data.conversations
            : [];

        this.renderConversationList();
    },

    renderConversationList() {
        const list = document.getElementById("conversationList");
        if (!list) return;

        list.replaceChildren();

        if (this.conversations.length === 0) {
            const empty = document.createElement("p");
            empty.textContent = "अभी कोई पुरानी बातचीत नहीं है।";
            list.appendChild(empty);
            return;
        }

        this.conversations.forEach(chat => {
            const button = document.createElement("button");

            button.type = "button";
            button.textContent = chat.title || "New Chat";
            button.style.cssText = `
                display:block;
                width:100%;
                padding:10px;
                margin-top:7px;
                text-align:left;
                border:1px solid #24445c;
                border-radius:8px;
                background:${
                    chat.conversation_id === this.conversationId
                        ? "#16445a"
                        : "#101a2b"
                };
                color:white;
                cursor:pointer;
            `;

            button.addEventListener("click", () => {
                this.openConversation(chat.conversation_id);
            });

            list.appendChild(button);
        });
    },

    async newChat() {
        if (!this.userId) {
            this.updateStatus("पहले User ID तैयार होने दें।");
            return;
        }

        try {
            const data = await this.apiRequest("/conversations", {
                method: "POST",
                body: JSON.stringify({
                    user_id: this.userId,
                    title: "New Chat"
                })
            });

            if (!data.conversation_id) {
                throw new Error("नई चैट ID प्राप्त नहीं हुई।");
            }

            this.conversationId = data.conversation_id;
            this.conversation = [];

            this.clearMessages();
            this.renderConversationList();

            await this.loadConversations();

            this.updateStatus("नई बातचीत शुरू हो गई है।");
        } catch (error) {
            this.updateStatus(
                "नई चैट नहीं बन सकी: " + error.message
            );
        }
    },

    clearMessages() {
        const box = document.getElementById("chatMessages");
        if (!box) return;

        box.replaceChildren();

        const welcome = document.createElement("p");
        welcome.textContent =
            "नमस्कार! मैं R@NE AI हूँ। आपकी क्या सहायता कर सकता हूँ?";

        box.appendChild(welcome);
    },

    async openConversation(conversationId) {
        if (!this.userId || !conversationId) return;

        try {
            this.updateStatus("पुरानी बातचीत खोली जा रही है...");

            const query =
                "?user_id=" + encodeURIComponent(this.userId) +
                "&conversation_id=" + encodeURIComponent(conversationId);

            const data = await this.apiRequest(
                "/messages" + query
            );

            this.conversationId = conversationId;

            this.conversation = Array.isArray(data.messages)
                ? data.messages.map(message => ({
                    role: message.role,
                    content: message.content
                }))
                : [];

            const box = document.getElementById("chatMessages");

            if (box) {
                box.replaceChildren();

                this.conversation.forEach(message => {
                    if (message.role === "user") {
                        this.addMessage("आप", message.content);
                    } else if (message.role === "assistant") {
                        this.addMessage("R@NE AI", message.content);
                    }
                });

                if (this.conversation.length === 0) {
                    this.clearMessages();
                }
            }

            this.renderConversationList();
            this.updateStatus("पुरानी बातचीत खुल गई है।");

        } catch (error) {
            this.updateStatus(
                "बातचीत खोलने में समस्या: " + error.message
            );
        }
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

        if (!input || !button || this.isLoading) return;

        const message = input.value.trim();

        if (!message) return;

        if (!this.userId || !this.conversationId) {
            this.updateStatus("पहले नई चैट तैयार होने दें।");
            return;
        }

        this.isLoading = true;
        this.addMessage("आप", message);

        this.conversation.push({
            role: "user",
            content: message
        });

        input.value = "";
        button.disabled = true;
        button.textContent = "AI जवाब दे रहा है...";

        try {
            const response = await this.apiRequest("/chat", {
                method: "POST",
                body: JSON.stringify({
                    user_id: this.userId,
                    conversation_id: this.conversationId,
                    message: message
                
                })
            });

            if (
                typeof response.reply !== "string" ||
                !response.reply.trim()
            ) {
                throw new Error("AI से खाली जवाब मिला।");
            }
const allowedEmotions = [
    "happy",
    "serious",
    "thinking",
    "surprised",
    "neutral"
];

const emotion = allowedEmotions.includes(response.emotion)
    ? response.emotion
    : "neutral";

const avatarFrame = document.getElementById("picassu3D");

avatarFrame?.contentWindow?.postMessage(
    { emotion: emotion },
    "*"
);
            this.conversation.push({
                role: "assistant",
                content: response.reply
            });

            this.conversation = this.conversation.slice(-18);

            this.addMessage("R@NE AI", response.reply);
            this.speak(response.reply);

            await this.loadConversations();

            this.updateStatus("जवाब मिल गया। बातचीत सेव हो गई।");

        } catch (error) {
            this.addMessage(
                "सिस्टम",
                "अभी जवाब नहीं मिल पाया: " + error.message
            );

            this.updateStatus("संदेश भेजने में समस्या हुई।");

        } finally {
            this.isLoading = false;
            button.disabled = false;
            button.textContent = "संदेश भेजें";
        }
    },

    addMessage(sender, message) {
        const box = document.getElementById("chatMessages");
        if (!box) return;

        const item = document.createElement("div");

        item.style.cssText = `
            margin-bottom:14px;
            line-height:1.6;
            overflow-wrap:anywhere;
        `;

        const title = document.createElement("strong");

        title.style.color =
            sender === "आप" ? "#00eaff" : "#7dffb3";

        title.textContent = sender + ":";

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

        const cleanMessage = String(message)
            .replace(/```[\s\S]*?```/g, "कोड")
            .replace(/[*_`#]/g, "")
            .replace(/\[([^\]]+)\]\([^)]+\)/g, "$1");

        const speech = new SpeechSynthesisUtterance(cleanMessage);

        speech.lang = "hi-IN";
        speech.rate = 1;
        speech.pitch = 1;

        window.speechSynthesis.speak(speech);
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
