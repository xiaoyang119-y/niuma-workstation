/**
 * 牛马的工位 - AI 每日文案 Worker
 *
 * 部署到 Cloudflare Workers 后，把 Worker 地址填入 App 的隐藏管理员配置。
 * App 只访问你自己的 HTTPS 地址；AI 平台调用凭证/绑定保留在服务端，不写进 APK。
 *
 * wrangler.toml 示例：
 * name = "niuma-quote"
 * main = "src/index.js"
 * compatibility_date = "2026-12-01"
 *
 * [[ai]]
 * binding = "AI"
 *
 * 可选 KV 缓存：
 * [[kv_namespaces]]
 * binding = "QUOTE_CACHE"
 * id = "你的 KV ID"
 */

const SYSTEM_PROMPT = `
你是“牛马的工位”App 的文案生成器。
请生成适合打工人首页展示的中文短句，要求：
1. 一针见血、带一点自嘲和幽默，但不丧、不攻击用户；
2. 结尾保留行动力，像轻轻抽一鞭子，而不是贩卖焦虑；
3. 每条 12-36 个汉字，不使用引号、序号、emoji、脏话和政治敏感内容；
4. 只返回 JSON：{"quotes":["..."]}，不要输出解释。
`;

async function runModel(env, model, count) {
  const response = await env.AI.run(model, {
    messages: [
      { role: 'system', content: SYSTEM_PROMPT },
      { role: 'user', content: `请生成 ${count} 条不同角度的文案。` }
    ],
    response_format: { type: 'json_object' }
  });

  const raw = response?.response ?? response?.result?.response ?? response;
  const text = typeof raw === 'string' ? raw : JSON.stringify(raw);
  const parsed = JSON.parse(text);
  return Array.isArray(parsed.quotes)
    ? parsed.quotes.map((item) => String(item).trim()).filter(Boolean)
    : [];
}

async function generateQuotes(env, count = 12) {
  const models = [
    env.AI_MODEL,
    '@cf/meta/llama-3.1-8b-instruct',
    '@cf/meta/llama-3.3-70b-instruct-fp8-fast'
  ].filter(Boolean);

  let lastError = null;
  for (const model of [...new Set(models)]) {
    try {
      const quotes = await runModel(env, model, count);
      if (quotes.length > 0) return quotes.slice(0, count);
    } catch (error) {
      lastError = error;
    }
  }
  throw lastError || new Error('AI 返回为空');
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    // 可选：POST /refresh 并携带 x-admin-token，主动刷新 KV 缓存。
    if (request.method === 'POST' && url.pathname === '/refresh') {
      if (!env.ADMIN_TOKEN || request.headers.get('x-admin-token') !== env.ADMIN_TOKEN) {
        return Response.json({ error: 'unauthorized' }, { status: 401 });
      }
      const quotes = await generateQuotes(env, 20);
      if (env.QUOTE_CACHE) {
        await env.QUOTE_CACHE.put('quotes', JSON.stringify({ updatedAt: Date.now(), quotes }));
      }
      return Response.json({ ok: true, quotes });
    }

    try {
      let quotes = null;
      if (env.QUOTE_CACHE) {
        const cached = await env.QUOTE_CACHE.get('quotes', 'json');
        // 缓存 12 小时；也可由定时任务或 /refresh 更新。
        if (cached?.quotes && Date.now() - cached.updatedAt < 12 * 3600 * 1000) {
          quotes = cached.quotes;
        }
      }

      if (!quotes) {
        quotes = await generateQuotes(env, 12);
        if (env.QUOTE_CACHE) {
          await env.QUOTE_CACHE.put(
            'quotes',
            JSON.stringify({ updatedAt: Date.now(), quotes })
          );
        }
      }

      return Response.json({
        version: 1,
        updatedAt: Date.now(),
        quotes
      }, {
        headers: {
          'Cache-Control': 'public, max-age=3600',
          'Access-Control-Allow-Origin': '*'
        }
      });
    } catch (error) {
      return Response.json({
        version: 1,
        quotes: [
          '先把入口整理好，再谈改变世界。',
          '工具顺手一点，牛马也能少走弯路。'
        ],
        error: String(error?.message || error)
      }, { status: 200 });
    }
  }
};
