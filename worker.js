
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
      
