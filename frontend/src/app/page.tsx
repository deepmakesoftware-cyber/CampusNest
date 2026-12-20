import HomeActions from "./HomeActions";
import MumbaiSkyline from "./MumbaiSkyline";

export default function Home() {
  return (
    <main className="welcome">
      <div className="welcome-copy">
        <p className="eyebrow">Student housing in Mumbai</p>
        <h1>Sleep a little longer. <span>Still make it to class.</span></h1>
        <p className="welcome-intro">
          Find a PG, hostel or shared flat near your college.
          Compare rent, bills and travel time before you visit.
        </p>
        <HomeActions />
      </div>
      <MumbaiSkyline />
    </main>
  );
}
