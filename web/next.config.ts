import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  output: "standalone",
  // Policy markdown is read at runtime by the LangChain loader.
  outputFileTracingIncludes: { "/api/chat": ["./data/policies/**/*"] },
};

export default nextConfig;
