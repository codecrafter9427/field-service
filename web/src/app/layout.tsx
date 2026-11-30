import type { Metadata } from "next";

import "./globals.css";

export const metadata: Metadata = {
  title: "Field Service",
  description:
    "Dispatch, schedule, and technician job execution — Field Ops portfolio MVP",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
