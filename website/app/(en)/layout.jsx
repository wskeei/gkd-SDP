import { en } from "../site-copy";
import { siteMetadata } from "../site-metadata";

export const metadata = siteMetadata(en);

export default function Layout({ children }) {
  return <html lang="en"><body>{children}</body></html>;
}
