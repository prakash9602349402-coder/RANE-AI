// R@NE AI Cloudflare Worker

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization"
};

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      ...CORS_HEADERS,
      "Content-Type": "application/json"
    }
  });
}

function makeId(prefix = "id") {
  return `${prefix}_${crypto.randomUUID()}`;
}

async function readBody(request) {
  try {
    return await request.json();
  } catch {
    return null;
  }
}

async function ensureUser(db, userId) {
  await db.prepare(`
    INSERT OR IGNORE INTO users (user_id, display_name)
    VALUES (?, ?)
  `).bind(userId, "R@NE AI User").run();
}

async function createConversation(db, userId, title = "New Chat") {
  const id = makeId("conv");

  await db.prepare(`
    INSERT INTO conversations
      (conversation_id, user_id, title)
    VALUES (?, ?, ?)
  `).bind(id, userId, title).run();

  return id;
}

async function handleChat(request, env) {
  const body = await readBody(request);

  if (!body) {
    return json({ success: false, error: "Invalid JSON" }, 400);
  }

  const userId = String(body.user_id || "").trim();
  const message = String(body.message || "").trim();

  if (!userId || !message) {
    return json({
      success: false,
      error: "user_id and message are required"
    }, 400);
  }

  const db = env.DB;

  if (!db) {
    return json({
      success: false,
      error: "Database is not configured"
    }, 503);
  }

  await ensureUser(db, userId);

  let conversationId = String(body.conversation_id || "").trim();

  if (conversationId) {
    const owned = await db.prepare(`
      SELECT conversation_id
      FROM conversations
      WHERE conversation_id = ? AND user_id = ?
    `).bind(conversationId, userId).first();

    if (!owned) conversationId = "";
  }

  if (!conversationId) {
    conversationId = await createConversation(
      db,
      userId,
      message.slice(0, 60) || "New Chat"
    );
  }

  const history = await db.prepare(`
    SELECT role, content
    FROM messages
    WHERE conversation_id = ?
    ORDER BY created_at DESC
    LIMIT 20
  `).bind(conversationId).all();
  const savedMemory = await db.prepare(`
    SELECT memory_key, memory_value
    FROM user_memory
    WHERE user_id = ?
    ORDER BY updated_at DESC
  `).bind(userId).all();

  const memoryContext = (savedMemory.results || [])
    .map(item => `${item.memory_key}: ${item.memory_value}`)
    .join("\n");
  const messages = (history.results || [])
    .reverse()
    .map(item => ({
      role: item.role,
      content: item.content
    }));
      messages.unshift({
    role: "system",
    content: `You are R@NE AI. Reply naturally in the user's language.

Permanent user memory:
${memoryContext || "No saved memories yet."}

Use these memories when relevant. Do not invent personal facts.

At the end, provide your output as valid JSON only:
{
  "reply": "your complete conversational response",
  "emotion": "neutral",
  "memories": []
}

Choose exactly one emotion:
happy, serious, thinking, surprised, neutral.
Choose the emotion that best matches the meaning and tone of your reply.
Do not claim to experience real emotions.

Also identify useful long-term user information.
Save ordinary facts such as name, language, stable preferences,
interests and ongoing projects in the memories array.
Do not save temporary details, passwords, secrets,
or sensitive personal information.
If there is nothing useful to remember, return an empty array.
Never invent memories.`
  });
  messages.push({
    role: "user",
    content: message
  });

  const apiKey = env.OPENROUTER_API_KEY;

  if (!apiKey) {
    return json({
      success: false,
      error: "OPENROUTER_API_KEY is not configured",
      conversation_id: conversationId
    }, 500);
  }

  const aiResponse = await fetch(
    "https://openrouter.ai/api/v1/chat/completions",
    {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${apiKey}`,
        "Content-Type": "application/json",
        "HTTP-Referer": "https://rane-ai.prakash9602349402.workers.dev",
        "X-Title": "R@NE AI"
      },
      body: JSON.stringify({
        model: env.OPENROUTER_MODEL || "openrouter/free",
        messages
      })
    }
  );

  let aiData;

  try {
    aiData = await aiResponse.json();
  } catch {
    return json({
      success: false,
      error: "Invalid response from AI service"
    }, 502);
  }

  if (!aiResponse.ok) {
    return json({
      success: false,
      error: aiData.error?.message || "AI service error",
      conversation_id: conversationId
    }, 502);
  }

  const rawContent = aiData.choices?.[0]?.message?.content || "";
  let reply = rawContent;
  let emotion = "neutral";
  let memories = [];

  try {
    const cleaned = rawContent
      .replace(/^```json\s*/i, "")
      .replace(/^```\s*/i, "")
      .replace(/\s*```$/, "")
      .trim();

    const result = JSON.parse(cleaned);

    if (typeof result.reply === "string" && result.reply.trim()) {
      reply = result.reply.trim();
    }

    const allowedEmotions = [
      "happy",
      "serious",
      "thinking",
      "surprised",
      "neutral"
    ];

    if (allowedEmotions.includes(result.emotion)) {
      emotion = result.emotion;
    }

    if (Array.isArray(result.memories)) {
      memories = result.memories;
    }
  } catch {
    emotion = "neutral";
  }

  if (typeof reply !== "string" || !reply.trim()) {
    return json({
      success: false,
      error: "AI returned an empty response",
      conversation_id: conversationId
    }, 502);
  }
    let savedMemoryCount = 0;
  memories = memories.filter(
  item => String(item?.key || "").trim().toLowerCase() !== "name"
);
const nameMatch = message.match(
  /^\s*(?:मेरा नाम|my name is)\s+(?!क्या\b)([^,।.!?\n]+?)(?:\s+(?:है|हूँ|हूं|हैं)|[,।.!?\n]|$)/i
);

if (nameMatch) {
  memories = memories.filter(item => item?.key !== "name");

  memories.push({
    key: "name",
    value: nameMatch[1].trim()
  });
}
  for (const item of memories) {
    const key = String(item?.key || "").trim().toLowerCase();
    const value = String(item?.value || "").trim();

    const allowedKey =
      key === "name" ||
      key === "language" ||
      key === "communication_style" ||
      /^preference_[a-z0-9_]+$/.test(key) ||
      /^interest_[a-z0-9_]+$/.test(key) ||
      /^project_[a-z0-9_]+$/.test(key);

    const invalidName =
  key === "name" &&
  /^(क्या|कौन|किसका|किसकी|किसके|unknown|not sure)\s*[.!?।]?$/i.test(value);

if (!allowedKey || !value || value.length > 300 || invalidName) {
  continue;
}

    await db.prepare(`
      INSERT INTO user_memory
        (memory_id, user_id, memory_key, memory_value)
      VALUES (?, ?, ?, ?)
      ON CONFLICT(user_id, memory_key)
      DO UPDATE SET
        memory_value = excluded.memory_value,
        updated_at = CURRENT_TIMESTAMP
    `).bind(
      makeId("mem"),
      userId,
      key,
      value
    ).run();

    savedMemoryCount++;
  }
  await db.prepare(`
    INSERT INTO messages
      (message_id, conversation_id, role, content)
    VALUES (?, ?, ?, ?)
  `).bind(
    makeId("msg"),
    conversationId,
    "user",
    message
  ).run();

  await db.prepare(`
    INSERT INTO messages
      (message_id, conversation_id, role, content)
    VALUES (?, ?, ?, ?)
  `).bind(
    makeId("msg"),
    conversationId,
    "assistant",
    reply
  ).run();

  await db.prepare(`
    UPDATE conversations
    SET updated_at = CURRENT_TIMESTAMP
    WHERE conversation_id = ? AND user_id = ?
  `).bind(conversationId, userId).run();

  return json({
    success: true,
    user_id: userId,
    conversation_id: conversationId,
      reply,
    emotion,
    saved_memory_count: savedMemoryCount
  });
}

async function handleConversations(request, env) {
  const db = env.DB;

  if (!db) {
    return json({
      success: false,
      error: "Database is not configured"
    }, 503);
  }

  if (request.method === "POST") {
    const body = await readBody(request);
    const userId = String(body?.user_id || "").trim();

    if (!userId) {
      return json({
        success: false,
        error: "user_id required"
      }, 400);
    }

    await ensureUser(db, userId);

    const id = await createConversation(
      db,
      userId,
      String(body.title || "New Chat").slice(0, 100)
    );

    return json({
      success: true,
      conversation_id: id
    });
  }

  const url = new URL(request.url);
  const userId = String(
    url.searchParams.get("user_id") || ""
  ).trim();

  if (!userId) {
    return json({
      success: false,
      error: "user_id required"
    }, 400);
  }

  const result = await db.prepare(`
    SELECT conversation_id, title, created_at, updated_at
    FROM conversations
    WHERE user_id = ?
    ORDER BY updated_at DESC
  `).bind(userId).all();

  return json({
    success: true,
    conversations: result.results || []
  });
}

async function handleMessages(request, env) {
  const url = new URL(request.url);

  const userId = String(
    url.searchParams.get("user_id") || ""
  ).trim();

  const conversationId = String(
    url.searchParams.get("conversation_id") || ""
  ).trim();

  if (!userId || !conversationId) {
    return json({
      success: false,
      error: "user_id and conversation_id required"
    }, 400);
  }

  const owned = await env.DB.prepare(`
    SELECT conversation_id
    FROM conversations
    WHERE conversation_id = ? AND user_id = ?
  `).bind(conversationId, userId).first();

  if (!owned) {
    return json({
      success: false,
      error: "Conversation not found"
    }, 404);
  }

  const result = await env.DB.prepare(`
    SELECT message_id, role, content, created_at
    FROM messages
    WHERE conversation_id = ?
    ORDER BY created_at ASC
  `).bind(conversationId).all();

  return json({
    success: true,
    messages: result.results || []
  });
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: CORS_HEADERS
      });
    }

    try {
      const url = new URL(request.url);
      const path = url.pathname;

      if (path === "/api/status" && request.method === "GET") {
        return json({
          success: true,
          name: "R@NE AI",
          engine: "OpenRouter",
          database: env.DB ? "connected" : "missing",
          ready: Boolean(env.DB)
        });
      }

      if (
        path === "/api/chat" &&
        request.method === "POST"
      ) {
        return await handleChat(request, env);
      }

      if (
        path === "/api/conversations" &&
        ["GET", "POST"].includes(request.method)
      ) {
        return await handleConversations(request, env);
      }

      if (
        path === "/api/messages" &&
        request.method === "GET"
      ) {
        return await handleMessages(request, env);
      }
      if (
        path === "/api/pair/create" &&
        request.method === "POST"
      ) {
        const body = await readBody(request);
        const userId = String(body?.user_id || "").trim();

        if (!userId || !env.DB) {
          return json({ success: false, error: "Invalid request" }, 400);
        }

        const user = await env.DB.prepare(
          "SELECT user_id FROM users WHERE user_id = ?"
        ).bind(userId).first();

        if (!user) {
          return json({ success: false, error: "User not found" }, 404);
        }

        const random = new Uint32Array(1);
        crypto.getRandomValues(random);

        const code = String(random[0] % 100000000).padStart(8, "0");

        const digest = await crypto.subtle.digest(
          "SHA-256",
          new TextEncoder().encode(code)
        );

        const codeHash = Array.from(new Uint8Array(digest))
          .map(b => b.toString(16).padStart(2, "0"))
          .join("");

        const expiresAt = Date.now() + 5 * 60 * 1000;

        await env.DB.prepare(`
          INSERT INTO device_pairings
          (pairing_id, code_hash, user_id, expires_at)
          VALUES (?, ?, ?, ?)
        `).bind(
          makeId("pair"),
          codeHash,
          userId,
          expiresAt
        ).run();

        return json({
          success: true,
          code,
          expires_at: expiresAt
        });
      }

      if (
        path === "/api/pair/redeem" &&
        request.method === "POST"
      ) {
        const body = await readBody(request);
        const code = String(body?.code || "").trim();

        if (!/^\d{8}$/.test(code) || !env.DB) {
          return json({ success: false, error: "Invalid code" }, 400);
        }

        const digest = await crypto.subtle.digest(
          "SHA-256",
          new TextEncoder().encode(code)
        );

        const codeHash = Array.from(new Uint8Array(digest))
          .map(b => b.toString(16).padStart(2, "0"))
          .join("");

        const pairing = await env.DB.prepare(`
          UPDATE device_pairings
          SET used_at = ?
          WHERE code_hash = ?
          AND used_at IS NULL
          AND expires_at > ?
          RETURNING user_id
        `).bind(Date.now(), codeHash, Date.now()).first();

        if (!pairing) {
          return json({
            success: false,
            error: "Code invalid, expired or already used"
          }, 400);
        }

        return json({
          success: true,
          user_id: pairing.user_id
        });
      }
      if (
        path === "/api/users" &&
        request.method === "POST"
      ) {
        const body = await readBody(request);
        const userId = String(body?.user_id || "").trim();

        if (!userId) {
          return json({
            success: false,
            error: "user_id required"
          }, 400);
        }

        if (!env.DB) {
          return json({
            success: false,
            error: "Database is not configured"
          }, 503);
        }

        await ensureUser(env.DB, userId);

        return json({
          success: true,
          user_id: userId
        });
      }

      return json({
        success: false,
        error: "API route not found"
      }, 404);

    } catch (error) {
      return json({
        success: false,
        error: error?.message || "Internal server error"
      }, 500);
    }
  }
};
