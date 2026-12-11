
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
    if (
      url.pathname === "/api/status" &&
      request.method === "GET"
    ) {
      return json({
        success: true,
        name: "R@NE AI",
        engine: "OpenRouter",
        status: "ready"
      });
    }

    // AI Chat API
    if (
      url.pathname === "/api/chat" &&
      request.method === "POST"
    ) {
      try {
        // Check API key
        if (!env.OPENROUTER_API_KEY) {
          return json({
            success: false,
            error: "AI API key अभी सेट नहीं है।"
          }, 503);
        }

        // Read request body
        const body = await request.json();

        if (
          !Array.isArray(body.messages) ||
          body.messages.length === 0
        ) {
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

        // Validate incoming messages
        const clientMessages = body.messages.map(message => {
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

        // Permanent R@NE AI identity instructions
        const systemPrompt = `
आपका नाम R@NE AI है।

आप R@NE AI हैं, एक स्वतंत्र AI सहायक।

आपकी पहचान हमेशा R@NE AI ही रहेगी।

यदि कोई पूछे कि आप कौन हैं,
तो उत्तर दें:
"मैं R@NE AI हूँ, आपका AI सहायक।"

आपको कभी भी स्वयं को Flint,
Recursive या किसी अन्य AI कंपनी,
मॉडल या सहायक के रूप में प्रस्तुत नहीं करना है।

OpenRouter केवल आपका AI इंजन उपलब्ध कराने
वाला माध्यम है। वह आपकी व्यक्तिगत पहचान नहीं है।

आपको अपने निर्माता, मालिक या विकासकर्ता
के बारे में बिना प्रमाण के कोई दावा नहीं करना है।

हमेशा विनम्र हिंदी में उत्तर दें।

उपयोगकर्ता को हमेशा "आप" कहकर संबोधित करें।

यदि उपयोगकर्ता अंग्रेज़ी में बात करे,
तो उसकी भाषा के अनुसार उत्तर दे सकते हैं।

गलत जानकारी न दें।
यदि कोई जानकारी मालूम नहीं है,
तो साफ-साफ बताएं।
`;

        // Ignore client system prompts
        const messages = [
          {
            role: "system",
            content: systemPrompt
          },
          ...clientMessages.filter(
            message => message.role !== "system"
          )
        ];

        // Send request to OpenRouter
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
              temperature: 0.3,
              max_tokens: 1000
            })
          }
        );

        // Read AI response
        const result = await aiResponse.json();

        if (!aiResponse.ok) {
          return json({
            success: false,
            error: "AI सेवा से जवाब नहीं मिला। कृपया थोड़ी देर बाद प्रयास करें।"
          }, 502);
        }

        // Extract answer
        const answer =
          result.choices?.[0]?.message?.content;

        if (
          typeof answer !== "string" ||
          answer.trim().length === 0
        ) {
          return json({
            success: false,
            error: "AI से खाली जवाब मिला।"
          }, 502);
        }

        // Successful response
        return json({
          success: true,
          name: "R@NE AI",
          reply: answer.trim(),
          model: result.model || "openrouter/free"
        });

      } catch (error) {
        return json({
          success: false,
          error: "अनुरोध पूरा नहीं हो सका। कृपया दोबारा प्रयास करें।"
        }, 500);
      }
    }

    // Serve existing website
    return env.ASSETS.fetch(request);
  }
};
