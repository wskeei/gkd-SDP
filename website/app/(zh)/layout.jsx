import { zh } from "../site-copy";
import { siteMetadata } from "../site-metadata";

export const metadata = siteMetadata(zh);

export default function Layout({ children }) {
  return <html lang="zh-CN"><body>{children}</body></html>;
}
