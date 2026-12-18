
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
    
