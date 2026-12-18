export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    const corsHeaders = {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
      "Content-Type": "application/json; charset=utf-8"
    };

    const json = (data, status = 200) =>
      new Response(JSON.stringify(data), {
        status,
        headers: corsHeaders
      });

    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: corsHeaders
      });
    }

    const makeId = () => crypto.randomUUID();

    const getBody = async () => {
      try {
        return await request.json();
      } catch {
        return null;
      }
    };

    const validId = value =>
      typeof value === "string" &&
      value.length >= 10 &&
      value.length <= 100;

    try {
      if (!env.DB) {
        return json({
          success: false,
          error: "D1 Database Binding DB उपलब्ध नहीं है।"
        }, 503);
      }

      if (
        url.pathname === "/api/status" &&
        request.method === "GET"
      ) {
        return json({
          success: true,
          name: "R@NE AI",
          engine: "OpenRouter",
          database: "connected",
          status: "ready"
        });
      }

      const getUser = async userId =>
        env.DB.prepare(
          "SELECT user_id FROM users WHERE user_id = ?"
        ).bind(userId).first();

      const getConversation = async (conversationId, userId) =>
        env.DB.prepare(
          `SELECT conversation_id, title, created_at, updated_at
           FROM conversations
           WHERE conversation_id = ?
           AND user_id = ?
           AND is_archived = 0`
        ).bind(conversationId, userId).first();

      const createConversation = async (userId, title) => {
        const id = makeId();

        await env.DB.prepare(
          `INSERT INTO conversations
           (conversation_id, user_id, title)
           VALUES (?, ?, ?)`
        ).bind(
          id,
          userId,
          String(title || "New Chat").slice(0, 100)
        ).run();

        return id;
      };

      // User बनाना या पहले से मौजूद User प्राप्त करना
      if (
        url.pathname === "/api/users" &&
        request.method === "POST"
      ) {
        const body = await getBody();

        if (!body) {
          return json({
            success: false,
            error: "गलत JSON अनुरोध।"
          }, 400);
        }

        const userId = validId(body.user_id)
          ? body.user_id
          : makeId();

        await env.DB.prepare(
          `INSERT OR IGNORE INTO users
           (user_id, display_name)
           VALUES (?, ?)`
        ).bind(
          userId,
          String(body.display_name || "R@NE AI User").slice(0, 100)
        ).run();

        return json({
          success: true,
          user_id: userId
        });
      }

      // नई बातचीत बनाना
      if (
        url.pathname === "/api/conversations" &&
        request.method === "POST"
      ) {
        const body = await getBody();

        if (!body || !validId(body.user_id)) {
          return json({
            success: false,
            error: "सही user_id आवश्यक है।"
          }, 400);
        }

        if (!await getUser(body.user_id)) {
          return json({
            success: false,
            error: "User नहीं मिला।"
          }, 404);
        }

        const conversationId = await createConversation(
          body.user_id,
          body.title || "New Chat"
        );

        return json({
          success: true,
          conversation_id: conversationId
        });
      }
  
      // User की सभी पुरानी बातचीत प्राप्त करना
      if (
        url.pathname === "/api/conversations" &&
        request.method === "GET"
      ) {
        const userId = url.searchParams.get("user_id");

        if (!validId(userId)) {
          return json({
            success: false,
            error: "सही user_id आवश्यक है।"
          }, 400);
        }

        if (!await getUser(userId)) {
          return json({
            success: false,
            error: "User नहीं मिला।"
          }, 404);
        }

        const result = await env.DB.prepare(
          `SELECT conversation_id, title, created_at, updated_at
           FROM conversations
           WHERE user_id = ?
           AND is_archived = 0
           ORDER BY updated_at DESC
           LIMIT 100`
        ).bind(userId).all();

        return json({
          success: true,
          conversations: result.results || []
        });
      }

      // पुरानी बातचीत के संदेश प्राप्त करना
      if (
        url.pathname === "/api/messages" &&
        request.method === "GET"
      ) {
        const userId = url.searchParams.get("user_id");
        const conversationId =
          url.searchParams.get("conversation_id");

        if (!validId(userId) || !validId(conversationId)) {
          return json({
            success: false,
            error: "user_id और conversation_id आवश्यक हैं।"
          }, 400);
        }

        const conversation = await getConversation(
          conversationId,
          userId
        );

        if (!conversation) {
          return json({
            success: false,
            error: "बातचीत नहीं मिली।"
          }, 404);
        }

        const result = await env.DB.prepare(
          `SELECT message_id, role, content, created_at
           FROM messages
           WHERE conversation_id = ?
           ORDER BY created_at ASC, rowid ASC
           LIMIT 500`
        ).bind(conversationId).all();

        return json({
          success: true,
          conversation,
          messages: result.results || []
        });
      }

      // AI Chat की शुरुआत
      if (
        url.pathname === "/api/chat" &&
        request.method === "POST"
      ) {
        if (!env.OPENROUTER_API_KEY) {
          return json({
            success: false,
            error: "OPENROUTER_API_KEY Secret उपलब्ध नहीं है।"
          }, 503);
        }

        const body = await getBody();

        if (!body) {
          return json({
            success: false,
            error: "अनुरोध का JSON सही नहीं है।"
          }, 400);
        }

        const userId = body.user_id;
        let conversationId = body.conversation_id;

        if (!validId(userId)) {
          return json({
            success: false,
            error: "user_id आवश्यक है।"
          }, 400);
        }

        if (!await getUser(userId)) {
          return json({
            success: false,
            error: "User नहीं मिला।"
          }, 404);
        }

        if (
          !Array.isArray(body.messages) ||
          body.messages.length === 0 ||
          body.messages.length > 20
        ) {
          return json({
            success: false,
            error: "संदेशों की संख्या सही नहीं है।"
          }, 400);
        }

        const clientMessages = [];

        for (const message of body.messages) {
          if (
            !message ||
            !["system", "user", "assistant"].includes(message.role) ||
            typeof message.content !== "string" ||
            !message.content.trim() ||
            message.content.length > 12000
          ) {
            return json({
              success: false,
              error: "संदेश का प्रारूप सही नहीं है।"
            }, 400);
          }

          if (message.role !== "system") {
            clientMessages.push({
              role: message.role,
              content: message.content
            });
          }
        }

        const lastUserMessage = [...clientMessages]
          .reverse()
          .find(message => message.role === "user");

        if (!lastUserMessage) {
          return json({
            success: false,
            error: "कृपया अपना संदेश भेजें।"
          }, 400);
        }

        if (conversationId) {
          if (!validId(conversationId)) {
            return json({
              success: false,
              error: "conversation_id सही नहीं है।"
            }, 400);
          }

          const existing = await getConversation(
            conversationId,
            userId
          );

          if (!existing) {
            return json({
              success: false,
              error: "यह बातचीत उपलब्ध नहीं है।"
            }, 404);
          }
        } else {
          conversationId = await createConversation(
            userId,
            lastUserMessage.content.slice(0, 60)
          );
        }

        // User का नया संदेश सेव करना
        await env.DB.prepare(
          `INSERT INTO messages
           (message_id, conversation_id, role, content)
           VALUES (?, ?, ?, ?)`
        ).bind(
          makeId(),
          conversationId,
          "user",
          lastUserMessage.content
        ).run();

        // पहली बातचीत का शीर्षक तय करना
        await env.DB.prepare(
          `UPDATE conversations
           SET title = CASE
             WHEN title = 'New Chat'
             THEN ?
             ELSE title
           END,
           updated_at = CURRENT_TIMESTAMP
           WHERE conversation_id = ?`
        ).bind(
          lastUserMessage.content.slice(0, 60),
          conversationId
        ).run();
          
