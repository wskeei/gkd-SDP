import { siteMetadata } from "../site-metadata";

export const metadata = siteMetadata(
  "en",
  "SwipeGap · An open-source focus tool for Android",
  "Keep the apps. Break the scroll. Set limits for distracting apps and websites with usage requests, focus sessions, and on-device reviews.",
);

export default function Layout({ children }) {
  return <html lang="en"><body>{children}</body></html>;
}
