
export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    const corsHeaders = {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "POST, GET, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
      "Content-Type": "application/json; charset=utf-8"
    };

    const json = (data, status = 200) =>
      new Response(JSON.stringify(data), {
        status,
        headers: corsHeaders
      });

    // CORS preflight
    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: corsHeaders
      });
    }

    // AI API status check
    if (url.pathname === "/api/status" && request.method === "GET") {
      return json({
        success: true,
        name: "R@NE AI",
        engine: "OpenRouter",
        status: "ready"
      });
    }

    // AI Chat API
    if (url.pathname === "/api/chat" && request.method === "POST") {
      try {
        if (!env.OPENROUTER_API_KEY) {
          return json({
            success: false,
            error: "AI API key अभी सेट नहीं है।"
          }, 503);
        }

        const body = await request.json();

        if (!Array.isArray(body.messages) || body.messages.length === 0) {
          return json({
            success: false,
            error: "कृपया अपना संदेश भेजें।"
          }, 400);
        }

        if (body.messages.length > 20) {
          return json({
            success: false,
            error: "एक बार में अधिकतम 20 संदेश भेज सकते हैं।"
          }, 400);
        }

        const messages = body.messages.map(message => {
          if (
            !["system", "user", "assistant"].includes(message.role) ||
            typeof message.content !== "string" ||
            message.content.length > 12000
          ) {
            throw new Error("Invalid message format");
          }

          return {
            role: message.role,
            content: message.content
          };
        });

        const aiResponse = await fetch(
          "https://openrouter.ai/api/v1/chat/completions",
          {
            method: "POST",
            headers: {
              "Authorization": `Bearer ${env.OPENROUTER_API_KEY}`,
              "Content-Type": "application/json",
              "X-Title": "R@NE AI"
            },
            body: JSON.stringify({
              model: "openrouter/free",
              messages,
              temperature: 0.7,
              max_tokens: 1000
            })
          }
        );

        const result = await aiResponse.json();

        if (!aiResponse.ok) {
          return json({
            success: false,
            error: "AI सेवा से जवाब नहीं मिला। कृपया थोड़ी देर बाद प्रयास करें।"
          }, 502);
        }

        const answer = result.choices?.[0]?.message?.content;

        if (!answer) {
          return json({
            success: false,
            error: "AI से खाली जवाब मिला।"
          }, 502);
        }

        return json({
          success: true,
          reply: answer,
          model: result.model || "openrouter/free"
        });

      } catch (error) {
        return json({
          success: false,
          error: "अनुरोध पूरा नहीं हो सका।"
        }, 500);
      }
    }

    // Other requests: serve existing website
    return env.ASSETS.fetch(request);
  }
};
          
