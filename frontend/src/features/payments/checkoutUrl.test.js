import { expect, it } from "vitest";
import { checkoutUrl } from "./checkoutUrl";
it("only follows approved payment origins", () => {
  expect(checkoutUrl("https://www.bybit.com/pay/1")).toBe(
    "https://www.bybit.com/pay/1",
  );
  expect(checkoutUrl("bybitapp://open/route?x=1")).toContain("bybitapp:");
  for (const url of [
    "javascript:alert(1)",
    "https://bybit.com.evil.org",
    "http://bybit.com",
    "https://name:password@bybit.com",
  ])
    expect(() => checkoutUrl(url)).toThrow();
});
