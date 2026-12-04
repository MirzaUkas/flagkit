import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = dirname(fileURLToPath(import.meta.url));

function readJson(name) {
  const schema = JSON.parse(readFileSync(join(root, "schemas", name), "utf8"));
  if (!schema.$schema || !schema.title) {
    throw new Error(`${name} is missing $schema or title`);
  }
  return schema;
}

const context = readJson("evaluation-context.json");
const result = readJson("evaluation-result.json");
if (!context.required?.includes("features")) {
  throw new Error("evaluation context must require features");
}
if (result.type !== "array") {
  throw new Error("evaluation result must be an array");
}

const flags = readFileSync(join(root, "openapi", "flags-api.yaml"), "utf8");
const admin = readFileSync(join(root, "openapi", "admin-api.yaml"), "utf8");
for (const [name, text, paths] of [
  ["flags-api.yaml", flags, ["/api/v1/flags:", "/api/v1/identities:", "/api/v1/environment-document:", "/api/v1/analytics/flags:", "/api/v1/sse/stream:"]],
  ["admin-api.yaml", admin, ["/api/v1/auth/register:", "/api/v1/projects/{projectId}/features:", "/api/v1/environments/{environmentId}/webhooks:"]],
]) {
  if (!text.startsWith("openapi: 3.0.3")) {
    throw new Error(`${name} must declare OpenAPI 3.0.3`);
  }
  for (const path of paths) {
    if (!text.includes(path)) {
      throw new Error(`${name} missing ${path}`);
    }
  }
}

console.log("contracts ok");
