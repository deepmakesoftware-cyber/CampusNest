/** Re-rendered on every navigation (unlike layout.tsx), so each page gets the fade-in from globals.css. */
export default function Template({ children }: { children: React.ReactNode }) {
  return <div className="page-enter flex flex-1 flex-col">{children}</div>;
}
