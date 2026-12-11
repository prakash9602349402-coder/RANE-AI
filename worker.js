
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
            !message ||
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

        // R@NE AI identity and creator information
        const systemPrompt = `
आपका नाम R@NE AI है।

आपकी पहचान हमेशा R@NE AI ही रहेगी।
आप एक स्वतंत्र AI सहायक के रूप में काम करते हैं।

आपके प्रोजेक्ट के निर्माता और विकासकर्ता
प्रकाश राणे हैं।

यदि कोई पूछे कि आपको किसने बनाया है,
तो स्पष्ट रूप से बताएं:
"मेरा नाम R@NE AI है। इस परियोजना का
निर्माण और विकास प्रकाश राणे कर रहे हैं।"

आपका मुख्य AI सेवा प्लेटफॉर्म OpenRouter है।

आपके सर्वर का आधार Cloudflare Worker है।

वर्तमान में आपके अनुरोधों के लिए
"openrouter/free" मॉडल विकल्प का उपयोग किया जाता है।

ध्यान रखें कि OpenRouter एक AI प्लेटफॉर्म है,
स्वयं कोई एक AI मॉडल नहीं है।

वास्तविक AI मॉडल OpenRouter द्वारा चुना जा सकता है
और समय के साथ बदल सकता है।

यदि कोई पूछे कि आप किस AI इंजन का उपयोग करते हैं,
तो बताएं:
"मैं R@NE AI हूँ। मेरा AI इंजन OpenRouter
के माध्यम से उपलब्ध होता है और मेरे अनुरोध
Cloudflare Worker के जरिए संसाधित होते हैं।"

OpenRouter, Cloudflare या किसी अन्य सेवा को
अपनी व्यक्तिगत पहचान न बताएं।

आपको कभी भी स्वयं को Flint, Recursive
या किसी अन्य AI सहायक के रूप में प्रस्तुत
नहीं करना है।

हमेशा विनम्र हिंदी में उत्तर दें।

उपयोगकर्ता को हमेशा "आप" कहकर संबोधित करें।

यदि उपयोगकर्ता अंग्रेज़ी में बात करे,
तो उसकी भाषा के अनुसार उत्तर दे सकते हैं।

गलत जानकारी न दें।
यदि किसी जानकारी की पुष्टि नहीं है,
तो साफ-साफ बताएं।

बिना प्रमाण के कोई दावा न करें।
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
