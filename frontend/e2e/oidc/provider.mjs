import { createHash, generateKeyPairSync, randomUUID, sign } from "node:crypto";
import { createServer } from "node:http";

const issuer = "http://127.0.0.1:8091";
const clientId = "rafiq-e2e";
const clientSecret = "rafiq-e2e-secret";
const redirectUri = "http://localhost:8080/login/oauth2/code/google";
const { publicKey, privateKey } = generateKeyPairSync("rsa", {
  modulusLength: 2048,
});
const jwk = {
  ...publicKey.export({ format: "jwk" }),
  kid: "e2e",
  alg: "RS256",
  use: "sig",
};
const authorizations = new Map();
const codes = new Map();

function json(response, status, data) {
  response.writeHead(status, { "Content-Type": "application/json" });
  response.end(JSON.stringify(data));
}

async function form(request) {
  let body = "";
  for await (const chunk of request) {
    body += chunk;
    if (body.length > 8192) throw new Error("Test provider form is too large");
  }
  return new URLSearchParams(body);
}

function idToken(claims, nonce) {
  const now = Math.floor(Date.now() / 1000);
  const encode = (value) =>
    Buffer.from(JSON.stringify(value)).toString("base64url");
  const header = encode({ alg: "RS256", kid: jwk.kid });
  const payload = encode({
    ...claims,
    iss: issuer,
    aud: clientId,
    iat: now,
    exp: now + 300,
    nonce,
  });
  const input = `${header}.${payload}`;
  return `${input}.${sign("RSA-SHA256", Buffer.from(input), privateKey).toString("base64url")}`;
}

async function handle(request, response) {
  const { pathname, searchParams } = new URL(request.url, issuer);
  if (request.method === "GET") {
    if (pathname === "/.well-known/openid-configuration") {
      return json(response, 200, {
        issuer,
        authorization_endpoint: `${issuer}/authorize`,
        token_endpoint: `${issuer}/token`,
        jwks_uri: `${issuer}/jwks`,
        response_types_supported: ["code"],
        subject_types_supported: ["public"],
        id_token_signing_alg_values_supported: ["RS256"],
        token_endpoint_auth_methods_supported: ["client_secret_basic"],
        code_challenge_methods_supported: ["S256"],
      });
    }
    if (pathname === "/jwks") return json(response, 200, { keys: [jwk] });
    if (pathname === "/authorize") {
      const authorization = Object.fromEntries(searchParams);
      if (
        authorization.client_id !== clientId ||
        authorization.redirect_uri !== redirectUri ||
        authorization.response_type !== "code" ||
        !authorization.state ||
        !authorization.nonce ||
        !authorization.code_challenge ||
        authorization.code_challenge_method !== "S256"
      ) {
        return json(response, 400, { error: "invalid_request" });
      }
      const id = randomUUID();
      authorizations.set(id, authorization);
      response.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
      return response.end(`<!doctype html>
        <html lang="en"><title>Rafiq test identity provider</title>
        <form method="post" action="/authorize">
          <input type="hidden" name="id" value="${id}">
          <label>Test identity email <input name="email" type="email"></label>
          <button type="submit" name="decision" value="allow">Authorize</button>
          <button type="submit" name="decision" value="deny">Deny</button>
        </form></html>`);
    }
  }

  if (request.method === "POST" && pathname === "/authorize") {
    const fields = await form(request);
    const id = fields.get("id");
    const authorization = authorizations.get(id);
    authorizations.delete(id);
    if (!authorization)
      return json(response, 400, { error: "invalid_request" });
    const callback = new URL(redirectUri);
    callback.searchParams.set("state", authorization.state);
    if (fields.get("decision") === "allow") {
      const email = fields.get("email")?.toLowerCase();
      if (!email) return json(response, 400, { error: "invalid_request" });
      const code = randomUUID();
      codes.set(code, {
        authorization,
        claims: { sub: `fixture:${email}`, email, email_verified: true },
      });
      callback.searchParams.set("code", code);
    } else {
      callback.searchParams.set("error", "access_denied");
    }
    response.writeHead(303, { Location: callback.toString() });
    return response.end();
  }

  if (request.method === "POST" && pathname === "/token") {
    const credentials = Buffer.from(`${clientId}:${clientSecret}`).toString(
      "base64",
    );
    if (request.headers.authorization !== `Basic ${credentials}`) {
      return json(response, 401, { error: "invalid_client" });
    }
    const fields = await form(request);
    const code = fields.get("code");
    const grant = codes.get(code);
    codes.delete(code);
    const verifier = fields.get("code_verifier");
    if (
      !grant ||
      !verifier ||
      fields.get("grant_type") !== "authorization_code" ||
      fields.get("redirect_uri") !== redirectUri ||
      createHash("sha256").update(verifier).digest("base64url") !==
        grant.authorization.code_challenge
    ) {
      return json(response, 400, { error: "invalid_grant" });
    }
    return json(response, 200, {
      access_token: randomUUID(),
      token_type: "Bearer",
      expires_in: 300,
      id_token: idToken(grant.claims, grant.authorization.nonce),
    });
  }

  return json(response, 404, { error: "not_found" });
}

createServer((request, response) => {
  handle(request, response).catch(() =>
    json(response, 400, { error: "invalid_request" }),
  );
}).listen(8091, "127.0.0.1");
