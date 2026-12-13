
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

    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: corsHeaders
      });
    }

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

    if (
      url.pathname === "/api/chat" &&
      request.method === "POST"
    ) {
      try {
        if (!env.OPENROUTER_API_KEY) {
          return json({
            success: false,
            error: "AI API key अभी सेट नहीं है।"
          }, 503);
        }

        let body;

        try {
          body = await request.json();
        } catch {
          return json({
            success: false,
            error: "अनुरोध का JSON सही नहीं है।"
          }, 400);
        }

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

        const clientMessages = body.messages.map(message => {
          if (
            !message ||
            !["system", "user", "assistant"].includes(message.role) ||
            typeof message.content !== "string" ||
            message.content.trim().length === 0 ||
            message.content.length > 12000
          ) {
            throw new Error("Invalid message format");
          }

          return {
            role: message.role,
            content: message.content
          };
        });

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

आपका AI सेवा प्लेटफॉर्म OpenRouter है।
आपके सर्वर का आधार Cloudflare Worker है।

वर्तमान में openrouter/free मॉडल विकल्प
का उपयोग किया जाता है।

OpenRouter एक AI प्लेटफॉर्म है,
स्वयं कोई एक AI मॉडल नहीं है।

वास्तविक AI मॉडल OpenRouter द्वारा चुना जा सकता है
और समय के साथ बदल सकता है।

अपनी पहचान किसी दूसरे AI सहायक के रूप में न बताएं।

हमेशा विनम्र हिंदी में उत्तर दें।
उपयोगकर्ता को हमेशा "आप" कहकर संबोधित करें।

यदि उपयोगकर्ता अंग्रेज़ी में बात करे,
तो उसकी भाषा के अनुसार उत्तर दे सकते हैं।

गलत जानकारी न दें।
यदि किसी जानकारी की पुष्टि नहीं है,
तो साफ-साफ बताएं।

बिना प्रमाण के कोई दावा न करें।
`;

        const messages = [
          {
            role: "system",
            content: systemPrompt
          },
          ...clientMessages.filter(
            message => message.role !== "system"
          )
        ];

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
              max_tokens: 1200
            })
          }
        );

        const responseText = await aiResponse.text();

        let result;

        try {
          result = JSON.parse(responseText);
        } catch {
          return json({
            success: false,
            error: "AI सेवा से सही JSON जवाब नहीं मिला।",
            http_status: aiResponse.status
          }, 502);
        }

        if (!aiResponse.ok) {
          const apiError =
            result.error?.message ||
            result.message ||
            "अज्ञात API त्रुटि";

          return json({
            success: false,
            error: "OpenRouter API त्रुटि: " +
              String(apiError).slice(0, 500),
            http_status: aiResponse.status
          }, 502);
        }

        const choice = result.choices?.[0];
        const message = choice?.message;
        let answer = message?.content;

        if (Array.isArray(answer)) {
          answer = answer
            .map(part => {
              if (typeof part === "string") {
                return part;
              }

              if (typeof part?.text === "string") {
                return part.text;
              }

              return "";
            })
            .join("");
        }

        if (
          typeof answer !== "string" ||
          answer.trim().length === 0
        ) {
          return json({
            success: false,
            error: "AI मॉडल ने खाली जवाब दिया। कृपया दोबारा प्रयास करें।",
            model: result.model || "unknown",
            finish_reason: choice?.finish_reason || null,
            refusal: message?.refusal || null
          }, 502);
        }

        return json({
          success: true,
          name: "R@NE AI",
          reply: answer.trim(),
          model: result.model || "openrouter/free"
        });

      } catch (error) {
        return json({
          success: false,
          error: "अनुरोध पूरा नहीं हो सका।",
          detail: String(error?.message || error).slice(0, 300)
        }, 500);
      }
    }

    return env.ASSETS.fetch(request);
  }
};

