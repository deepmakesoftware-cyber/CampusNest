# CampusNest — Scoring Algorithms and Listing Lifecycle

**Status: Proposed.** Values below are documented starting hypotheses. They are kept in one configuration
class so they can be tuned, and any change must be recorded here with its reason.

## 1. Accommodation Suitability Score (FR-1)

**Status: Implemented and tested (Phase 5).** Code: `recommendation/SuitabilityScorer.java` (pure Java, no database),
`RecommendationService.java` (loads real listings and ranks them). Tests: `SuitabilityScorerTest` (19 cases incl. all 7
required by the faculty) and `RecommendationApiTest` (end-to-end, totals checked by hand: 90 and 65).

Implementation notes (differences from the original proposal):
- Preferences store only the **maximum** budget; a minimum budget does not change the score (we never penalise a
  cheaper place), so it was dropped.
- The total is computed from the **rounded** part scores, so anyone can recompute it from the breakdown shown in the UI.
- Gender: listings are excluded only when the student's declared gender conflicts with a women-only / men-only
  policy. If the student has not declared a gender, the listing is shown with a note instead.
- Since Phase 8 the trust part uses real data: visible (not hidden) reviews, and listing reports an administrator
  UPHELD in the last 90 days (`recommendation/TrustSignals.java`).

### 1.1 Eligibility (hard filters — excluded, not scored)

1. Listing status is `PUBLISHED_AVAILABLE`.
2. Listing gender policy is compatible with the student (ANY, or matches the student's optional gender).
3. At least one room option has `beds_available > 0`.
4. Monthly cost ≤ budget max × **1.30** (30 % stretch tolerance: students often stretch slightly; beyond that
   the option is not realistic).

### 1.2 Components

The score is computed per **room option** (rent differs by room type); a listing's score is its best room
option's score. Each component is 0–100; the total is the weighted sum, rounded to an integer.

| Component | Weight | Rule |
|---|---|---|
| Budget | 30 % | Cost = rent + mandatory recurring monthly charges. Cost ≤ budget max → 100. Above: `100 × (1 − (cost − max) / (0.30 × max))`, reaching 0 at 30 % over. When the student gives a separate rent budget and bills budget (B11), budget max = rent + bills and the score is the same; the explanation adds whether rent and bills are each within their own budget, so a student can see which part is over. |
| Commute | 25 % | t = estimated minutes, T = student's max. t ≤ T/2 → 100; T/2 < t ≤ T → linear 100 → 70; T < t ≤ 1.5T → linear 70 → 0; beyond → 0. |
| Room type | 15 % | Student ranks acceptable room types. 1st choice 100, 2nd 70, 3rd 40, not ranked 0. |
| Amenities | 15 % | `(2 × must-haves met + nice-to-haves met) / (2 × must-haves + nice-to-haves) × 100`. Unknown = half credit. No amenity preferences → 100. |
| Trust | 15 % | Owner verified 35 + freshness (confirmed ≤ 14 days 30, ≤ 30 days 15, older 0) + rating 25 + no upheld reports in 90 days 10. |

**Rating sub-score:** Bayesian average `(3 × 3.5 + Σratings) / (3 + n)`, mapped to points as
`25 × (avg − 1) / 4`. With no reviews the prior (3.5) applies, so one 5★ review cannot dominate.

**Why these weights:** budget and commute are the two factors the problem statement emphasises and the
hardest to change after moving in (55 % together). Room type, amenities and trust are important but more
negotiable. Validation plan: a short survey of VJTI students ranking the factors; weights updated if results
differ significantly.

### 1.3 Missing data

| Situation | Handling | Shown to student |
|---|---|---|
| Charges not disclosed | Budget uses rent only | "Additional charges not disclosed" |
| No road/transit estimate | Straight-line distance × 1.3 detour factor at assumed speeds (below) | "Approximate estimate" |
| Amenity unknown | Half credit | "Wi-Fi: not specified by owner" |
| No reviews | Neutral prior | "No reviews yet" |
| Location missing | Impossible — required before submission | — |

A **data completeness** percentage is shown beside the score: commute (precise = 1, approximate = 0.5) plus one point
for each amenity the student cares about that the owner has answered, divided by the number of items.

**Approximate commute (Phase 5, `commute/ApproximateCommute.java`) — assumptions, to be validated with students:**

| Assumption | Value | Why |
|---|---|---|
| Road distance vs straight line | × 1.3 | Common rule of thumb for dense city street grids |
| Walking speed | 4.5 km/h | Typical planning value for adults |
| Auto-rickshaw average speed | 18 km/h + 5 min to find one | Assumed average including Mumbai traffic; not measured data |
| "Any" mode | walk if road distance ≤ 1.5 km, else auto-rickshaw | Practical choice for short trips |

Local train and bus need station/timetable data and are added in Phase 6; until then a train preference falls back
to the road estimate and the UI says so.

### 1.4 Interpretation

| Score | Label |
|---|---|
| 85–100 | Excellent match |
| 70–84 | Good match |
| 50–69 | Fair match |
| < 50 | Weak match |

Every component returns its score **and** a sentence, e.g. *"₹9,500 rent + ₹800 electricity = ₹10,300,
within your ₹11,000 budget."*

### 1.5 Planned test cases (Phase 5)

Excellent budget match · poor budget match (exactly 30 % over → 0) · excellent commute (t ≤ T/2) · room-type
mismatch · all amenities unknown · unverified owner · availability older than 30 days · ties broken by lower cost.

## 2. Roommate compatibility (FR-2)

**Status: Implemented and tested (Phase 7).** Code: `roommate/CompatibilityScorer.java` (pure Java),
`RoommateService.java`. Tests: `CompatibilityScorerTest` (9, incl. a hand-calculated 45% partial match) and
`RoommateApiTest` (7: privacy, request lifecycle, dealbreakers, blocking, roles).

Implementation details:
- Smoking answers: non-smoker / smokes outdoors only / smoker. "Cannot live with a smoker" excludes both kinds of smoker.
- Same-gender-only is a dealbreaker unless both genders are known and equal (conservative when unknown).
- Food (optional): same or "no preference" 100; two vegetarian-family answers (veg / eggetarian / vegan) 70;
  vegetarian-family vs non-veg 30.
- Areas: chosen from a list of localities near VJTI, or "anywhere near college" (matches everyone).
- Summary bands: ≥ 80 strong, ≥ 60 good, ≥ 40 mixed, otherwise many differences.
- Matches are visible only to students whose own profile is visible (reciprocity). Blocks hide both ways and close
  any open request. Max 10 new requests per day. One pending-or-accepted connection per pair (database index).

### 2.1 Candidates and dealbreakers

Only students with `discoverable = true` and completed core fields, in the same city, are candidates.
A pair is **excluded** (not shown) when:

- either requires a same-gender roommate and genders differ (or either has not provided gender), or
- one marked "cannot live with a smoker" and the other smokes, or
- their budget ranges do not overlap at all.

### 2.2 Weighted factors

| Factor | Weight | Score |
|---|---|---|
| Budget overlap | 20 | overlap width ÷ narrower range width |
| Preferred localities | 15 | shared ÷ union (Jaccard); "anywhere near college" matches all |
| Sleep schedule | 15 | EARLY/REGULAR/LATE: same 100, adjacent 50, opposite 0 |
| Cleanliness (1–5) | 15 | 100 − 25 × difference |
| Smoking (non-dealbreaker) | 10 | both non-smokers 100; outdoor-only smoker with non-smoker 50; both smokers 100 |
| Study environment | 10 | QUIET/MODERATE/LIVELY: same 100, adjacent 50, opposite 0 |
| Guests / social (1–5) | 5 | 100 − 25 × difference |
| Food preference (optional) | 5 | Only when both provided |
| Sharing size | 5 | same preference 100, else 0 |

**Missing optional data:** the factor is skipped and the remaining weights are re-normalised. The result
states "based on N of 9 factors". The score is symmetric (A→B = B→A).

### 2.3 Output

Percentage · list of matching preferences · list of differences/conflicts · one-line summary · disclaimer:
*"This is an estimate based on stated preferences, not a guarantee. Talk before deciding."*

### 2.4 Privacy

Before acceptance a match shows: first name + last initial, course, year, preferences. Contact details
appear only after both accept. Requests are rate-limited; users can block and report.

## 3. Listing lifecycle (FR-3)

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> PENDING_VERIFICATION : owner submits
    PENDING_VERIFICATION --> PUBLISHED_AVAILABLE : admin approves (beds available)
    PENDING_VERIFICATION --> PUBLISHED_UNAVAILABLE : admin approves (no beds)
    PENDING_VERIFICATION --> CHANGES_REQUESTED : admin requests changes (reason)
    PENDING_VERIFICATION --> REJECTED : admin rejects (reason)
    CHANGES_REQUESTED --> PENDING_VERIFICATION : owner resubmits
    PUBLISHED_AVAILABLE --> PUBLISHED_UNAVAILABLE : owner marks full
    PUBLISHED_UNAVAILABLE --> PUBLISHED_AVAILABLE : owner marks available
    PUBLISHED_AVAILABLE --> PENDING_VERIFICATION : owner makes material edit
    PUBLISHED_UNAVAILABLE --> PENDING_VERIFICATION : owner makes material edit
    PUBLISHED_AVAILABLE --> SUSPENDED : admin suspends (reason)
    PUBLISHED_UNAVAILABLE --> SUSPENDED : admin suspends (reason)
    SUSPENDED --> PUBLISHED_UNAVAILABLE : admin reinstates
    REJECTED --> [*]
```

**Status: Implemented and tested (Phase 3)** — `ListingLifecycle.java` (table), `ListingLifecycleService.java`
(the only code that changes a status), `ListingLifecycleTest` + `ListingWorkflowTest`.

**Rules**

- Submit requires (`SubmissionChecklist.java`): description ≥ 30 characters, street address and locality, 6-digit PIN
  code, a map location inside the Mumbai region, ≥ 1 room type with rent, ≥ 1 photo, and a yes/no answer for all
  8 core amenities. Missing items are returned as a list so the owner sees exactly what to fix.
- While a listing is under review the owner cannot edit it (409 `LISTING_UNDER_REVIEW`).
- Reject, request-changes and suspend require a written reason, shown to the owner.
- Material edits (title, description, address, location, property type, gender policy, amenities, photos) need
  re-review. Rent, charges and bed counts do not (owners must be able to keep prices and availability current).
- Reinstated listings return as `PUBLISHED_UNAVAILABLE`, so the owner must re-confirm availability.
- Stale availability (> 30 days unconfirmed) is a label and trust penalty, not a state.
- If an owner account is suspended, their listings are hidden from search (computed, not a state change).
- All transitions go through one `ListingLifecycleService` with an explicit allowed-transition table;
  anything else returns **409 Conflict**. Each transition writes `listing_status_history`.

**Owner verification** is separate: `UNVERIFIED → PENDING → VERIFIED | REJECTED`; VERIFIED can be revoked.

**Badge wording:** "Owner identity checked by CampusNest" (person) vs. "Listing reviewed by CampusNest"
(listing). Tooltip: *"Reviewed by CampusNest. This is not a guarantee of safety or condition — visit before
paying."*

## 4. Cost-versus-commute (FR-4)

**Status: Implemented and tested (Phase 6).** Code: `commute/CommuteService.java`, `CommuteModel.java`,
`FareCalculator.java`, `recommendation/ComparisonService.java`. Tests: `FareCalculatorTest`, `CommuteModelTest`,
`ComparisonApiTest`.

### 4.1 What is implemented

| Mode | Time estimate (assumption) | Monthly cost estimate | Source of cost |
|---|---|---|---|
| Walk | road km (straight × 1.3) at 4.5 km/h | ₹0 | — |
| Auto-rickshaw | road km at 18 km/h + 5 min waiting | (₹27 for first 1.5 km + ₹18.22/km) × 2 trips × college days | MMRTA tariff effective 1 Sep 2026 (reported by Time Out Mumbai citing Mid-Day) |
| BEST bus (non-AC) | road km at 13 km/h + 10 min waiting; **assumes a direct route exists** | slab fare (₹10 ≤ 5 km, ₹15 ≤ 10, ₹20 ≤ 15, ₹30 ≤ 20, ₹35 ≤ 25) × trips | BEST revision of 9 May 2025 (Free Press Journal) |
| Local train | **B9 route search** (section below): walk to one of the 3 nearest stations + wait + trains along the real lines, with changes + walk from a station near the college | monthly pass from admin-entered fare slabs, by distance along the track | **None entered**: no current official table could be verified on 2026-11-01, so pass cost shows "not available" |

- Stations: 59 stations from OpenStreetMap (2026-11-01) plus 43 more (2026-12-21) for the full Western, Central,
  Harbour and Trans-Harbour lines (© OpenStreetMap contributors, ODbL). Since B9 the order of stations on each line
  is curated by CampusNest and journeys follow the lines, with changes.
- Fare rules live in `fare_rules`, each with source and "applies from" date; admins add/remove them at
  `/admin/fares`. CampusNest never invents a fare: no rule → "not available".
- **Suggested mode** for the overall total: among available modes within the student's commute limit, the cheapest
  with a known cost (ties → faster); if none is within the limit, the fastest. The student can switch the mode.
- **Overall monthly cost** = rent of the compared room + compulsory monthly charges + travel cost of the chosen mode,
  shown only when all parts are known; otherwise "Incomplete — <reason>".
- The suitability score's commute part now uses the same estimates: the student's chosen mode if available, else
  the fastest practical option (walking only if ≤ 30 min; bus never auto-picked because routes are unknown).

- Compare up to 6 listings: rent, disclosed recurring charges, estimated transport cost, estimated time,
  distance, estimated overall monthly cost.
- **Transport cost** = fare per trip × trips per month (default 2 × 22 college days; student-editable).
  Fares come from `transport_fare_rules`, each with a source and "as of" date entered by an admin from
  official published tables. No fare is hard-coded.
- **Overall monthly cost** is shown only when every part is known; otherwise "Incomplete — <item> not
  disclosed".
- Every estimate carries an "Estimated" label and its source.
- **Modes:** walk and auto/taxi (OSRM road time, or straight-line × 1.3 fallback); local train (owner picks
  the nearest station; admin-maintained station → college time and monthly pass cost; walking time to the
  station computed).
- **Commute estimates are computed once** when a listing is approved (or its location changes) and cached in
  `commute_estimates`. Searches never call an external service.

## Best value: Pareto frontier (added 2026-12-20)

`ParetoFrontier.of(points)` keeps the listings that no other listing beats on **both** monthly cost and commute
time (lower is better for each). Sort by cost then minutes, sweep from cheapest to dearest keeping the quickest
commute seen so far; a listing is kept only if it is quicker than every cheaper one (identical points are all kept).
O(n log n). Used for recommendations (cost = rent + compulsory charges, time = estimated commute) and for each
travel mode on the compare page (cost = estimated monthly total). Tests: `ParetoFrontierTest`, `ComparisonApiTest`.

## Abusive-language filter (B13, added 2026-12-20)

**Where:** enquiry messages and replies, reviews, the roommate "about" text and roommate request messages, listing
titles/descriptions/charge descriptions/amenity notes, display names and business names. Each such field carries the
`@CleanLanguage` validation annotation, so the check runs on the server before anything is saved or sent; a browser
cannot skip it.

**Word list:** `backend/src/main/resources/moderation/blocked-terms.txt`, English plus romanised and Devanagari
Hindi/Marathi. `word` entries match only a whole word; `part` entries match inside a word. Terms that occur inside
ordinary Indian surnames and places (Shitole, Randive, Chodankar, Bhosale, Gandhi) are whole-word only. The list
should be reviewed by native speakers before a real launch.

**Matching steps** (`LanguageFilter`):
1. Unicode NFKC, lower-case, remove accents from Latin letters ("fück" → "fuck"). Devanagari vowel signs are kept.
2. Split into words on spaces and separating punctuation. A leading/trailing "!" is punctuation ("shit!").
3. Inside a word, undo look-alikes (0→o 1→i 3→e 4→a 5→s 7→t 8→b @→a $→s !→i) and drop dots, dashes and stars
   ("f.u.c.k", "sh!t", "@ss", "a55"). Words with no letters (prices, dates) are skipped.
4. If a letter repeats three or more times, also try it shortened to two and to one ("assss", "fuuuck"). Doubles are
   left alone, so "bcc" and "MCC" never become "bc" / "mc".
5. Three or more single letters in a row are joined and checked ("f u c k").

**On a match:** HTTP 400 with code `INAPPROPRIATE_LANGUAGE`, a message naming the word masked ("f***") and the field
in `fields`; nothing is saved. One `language_blocks` row records who, where and which term (in its own transaction, so
it survives the failed request). Administrators see the 30-day count on the Users page and can filter
"Flagged for language" (most refusals first, 3+ shown in red) and suspend the account.

**Limits:** a list cannot understand context or new slang; misspellings not in the list pass. It is a first line of
defence alongside reports and admin review, not a replacement for them.

## Gap-stay planner (B15, added 2026-12-20)

**Problem (faculty feedback):** "15 din mai khaali hone wala hai, toh tab tak vo kaha rahega?" The room a student
wants is full now and frees up in N days; where do they stay until then?

**Data:** a full room type can carry a *next bed free on* date (owner editor or the quick availability panel; it is
dropped once a bed is free or the date has passed, and refused if more than a year ahead). A listing can say it takes
*short stays* with a nightly rate (₹100–20,000) and minimum nights (1–60). Nothing is estimated: only owners who
declared short stays are offered.

**Input:** arrival date (default today) and move-in date (default: the target room's "next bed free on").
Gap = move-in − arrival, 1 to 90 nights; past arrival dates are refused.

**Steps** (`GapStayPlanner`, pure):
1. Candidates = visible listings with short stays.
2. Leave out, and count by reason: no free bed now; not open to the student's gender (same rule as recommendations);
   minimum nights longer than the gap.
3. Total cost = nightly rate × nights. Order by total, then commute minutes, then title.
4. Mark *Cheapest* and *Quickest to college* only when there is more than one distinct value to compare.
5. For each option also show the commute estimate to the college (same commute model as recommendations) and the
   straight-line distance to the place the student is waiting for, which matters when moving belongings
   (0 km = same building, no second move).

If the target room has a free bed now, the planner says no gap stay is needed. The student can message an owner from
the result with a prefilled, editable text that states the exact dates and nights.

## Accommodation failure recovery, "Plan B" (B16, added 2026-12-20)

**Alerts.** For every listing the student saved or messaged: if it is no longer visible (suspended, back under
review, rejected, owner inactive) the alert says *no longer listed*, never why; if it is visible but
`PUBLISHED_UNAVAILABLE` the alert says *now full*, with the earliest "next bed free on" date if the owner gave one
(which links to the gap-stay planner). "Since" is the time of the listing's last status change. A dismissed alert
stays hidden until the listing's status changes again after the dismissal. The dashboard shows a banner while any
alert is open.

**Alternatives.** The student's normal recommendations (same eligibility, budget stretch, scoring), minus the place
that fell through, each with:
- `kmFromFailed`: straight-line distance from the failed place (same area = same commute, same shops),
- `costDifference`: this place's monthly cost (best room, rent + compulsory bills) minus the failed place's
  cheapest monthly cost,
- whether the student already messaged it, and whether it takes short stays.
The page can sort by best match, closest to the failed place, or cheapest. A hidden listing can be used as the failed
place only by a student who had saved or messaged it, so suspended listings are not exposed to others.

**Urgent messages.** One message to 1–5 chosen owners, sent through the normal enquiry rules (daily limit for new
conversations, abusive-language check, contact sharing only if ticked). Each owner's result is reported separately,
so one failure does not stop the rest.

**Safety prompts.** If the reason is "not as described" or "unsafe", the page shows what to keep (photos, receipts,
chats), the emergency number 112, and a Report button for the listing if it is still listed.

## Group matching: households (B17, added 2026-12-20)

A **household** is a group of students who live, or will live, together (up to 6). It can advertise 0–5 open spots.

**Group score.** For a student looking at a household:
1. Score the student against every member with the normal pair score (section 2), using both people's profiles.
2. The household is ruled out if the student has a dealbreaker with any one member (section 2.1), or if the rent per
   person is above the student's maximum budget.
3. Otherwise: group % = round(0.7 × average pair % + 0.3 × weakest pair %). The weakest member is named on screen.

Why not a plain average: everyone shares the kitchen and bathroom, so one poor fit matters more than an average shows.
Example (the sample data): Asha fits Meera 87% and Priya 45%. Average 66%, weakest 45%,
so 0.7 × 66 + 0.3 × 45 = 59.7, which rounds to **60%**. A plain average would have said 66%.

**Notes (not scored).** A student who asked for one roommate sees how many people they would be sharing with.

**Joining.**
- *Invite*: a member can invite only their own accepted roommate connections; the invitee accepts or declines.
- *Ask to join*: allowed only for a household with an open spot that the student is compatible with. At most 5 a day,
  and no repeat request for 30 days after a household says no.
- **Every current member must approve**; one "no" declines. When the last yes comes in, the student joins, the
  household loses an open spot, and the student's other pending invitations and requests close. If the household has
  no open spot left, the remaining requests close too.
- Leaving is always allowed. If someone leaves, a request that everyone remaining has approved goes through. The last
  member leaving deletes the household.

**Privacy.** Outsiders see the household's name, area, rent, open spots and each member's preview (first name and
initial, course, stated habits), never full names or contact details. Members see each other's full names and
contacts. A block between the student and any member hides the household both ways and stops requests.

## Anticipated-conflict simulator (B20, added 2026-12-20)

Builds a typical week (Monday to Sunday, 168 hours) for two students from their roommate profiles and counts the
hours and evenings where their routines clash. It is a conversation starter with fixed, stated assumptions, not a
prediction; the page lists the assumptions. Pure code in `ConflictSimulator`; nothing is stored.

**Assumptions.**
- College 9:00–17:00, Monday to Friday. They share a bedroom.
- Asleep from: early 22:00, regular midnight, late 02:00 (matching the profile labels). Up at 6:00 / 7:00 / 8:00.
  An hour later on Friday and Saturday nights, and an hour later up on Saturday and Sunday.
- Study at home 19:00–21:00 on weekdays, 11:00–12:00 at weekends.
- Noise: a "lively" studier has music or calls from 19:00 on weekdays (14:00 at weekends) until bed, including while
  studying; "moderate" only on Friday and Saturday from 20:00.
- Guests (1–5): 0, 1, 2, 3 or 5 evenings a week on fixed days; 18:00–22:00, until 23:00 on Friday and Saturday.

**Each hour** each person is asleep, out, studying, at home, has guests, or is noisy (in that order of priority).
- *Sleep clash*: one is asleep and the other is at home and awake. Mild (1 point) if just up; serious (3) if noisy
  or with guests.
- *Study clash* (3 points): one is studying and the other has guests; or a quiet studier while the other is noisy.

**Weekly counts outside the hour grid.**
- Guests: the difference in guest evenings a week.
- Morning: weekday mornings when both get up in the same hour.
- Cleaning: 0 / 1 / 3 / 5 disagreements for a 0 / 1 / 2 / 3+ point difference in tidiness.
- Kitchen: dinners with food the other does not eat (non-veg 3 a week, eggs 2), for vegetarian, vegan or
  eggetarian housemates.
- Smoking: 5 a week for an indoor smoker with a non-smoker (7 if they cannot live with a smoker); 1 or 2 for an
  outdoor smoker.

**Risk levels** (weekly total at or above): 

| Category | Low | Medium | High |
|---|---|---|---|
| Sleep | 1 | 8 | 30 |
| Study | 1 | 3 | 7 |
| Guests | 1 | 2 | 4 |
| Morning | 1 | 3 | 6 |
| Cleaning | 1 | 3 | 5 |
| Kitchen | 1 | 2 | 4 |
| Smoking | 1 | 5 | 7 |

Worked example: an early sleeper with a regular one gives 21 sleep points: 22:00 and 23:00 on five nights, 23:00 and
00:00 on Friday and Saturday nights, 06:00 on weekdays and 07:00 at weekends. That is **medium**; early with late
gives 42, **high**.

Each category shows up to three example moments (serious ones first), and a suggested house rule when there is any
clash. **What if**: the student can change their own sleep, study style, guests and tidiness for one run; the saved
profile is unchanged.

**Who can be simulated.** Only someone whose habits the student can already see: a roommate connection, a fellow
household member, a student with a pending request involving the student's household (either way), a member of a
compatible household that has an open spot, or a compatible student in their matches. Blocks hide it both ways.

## Roommate agreement compiler (B18, added 2026-12-20)

`AgreementCompiler` writes house rules from every party's roommate profile (pure code). An agreement is for two
connected students, or for every member of a household (then the household's rent is used).

| Clause | Written from | Marked "discuss" when |
|---|---|---|
| Rent and bills | household rent, everyone's budget | rent unknown, or above someone's budget |
| Quiet hours | earliest bedtime to latest wake-up (e.g. 22:00 to 08:00) | simulator sleep risk is medium or high for any pair |
| Study time | quiet study 19:00–21:00 if anyone studies in silence; otherwise "ask for quiet before exams" | study risk medium/high |
| Guests | at most (fewest guest evenings anyone expects + 1) a week | guests risk medium/high |
| Cleaning | weekly rota; shared areas kept to the tidiest person's standard | cleaning risk medium/high |
| Kitchen | separate utensils if vegetarians and meat/egg eaters share; otherwise shared | kitchen risk medium/high |
| Smoking | smoke-free home, or smoking only outside the building | smoking risk medium/high |
| Mornings (only if someone gets up at the same time) | 20-minute bathroom slots, order rotates weekly | never (it is the solution) |
| Belongings, keys and safety, moving out (30 days' notice), when something bothers you | standard text | never |

"Risk" is the B20 conflict simulator's category risk, taken as the worst over every pair of parties. Each clause
stores what it was based on ("Meera J. sleeps early; Priya N. sleeps late").

**Editing together.** Any party can rename, edit a clause, mark it agreed or to discuss, add their own clause
(starts as "discuss"; at most 40 clauses) or remove one. Every change raises the agreement's revision. A change
must name the revision it was made on; if someone else changed the agreement meanwhile, it is refused (409
`STALE_REVISION`) and the page reloads their version, so nobody overwrites another person's change unseen.
**Rebuild** writes the generated clauses again from current profiles (custom clauses stay) and, for a household,
updates the parties to its current members; the page warns when members have changed. Clause text goes through the
abusive-language filter (B13).

## Agreement e-signature (B19, added 2026-12-20)

An **electronic acknowledgement** between roommates, not Aadhaar eSign, not stamped or registered, and not a
replacement for the rental agreement with the owner. The page says so next to the signing form.

**What is signed.** The canonical text of the current version (`AgreementText`): the title, `Between:` the parties'
names (sorted), `Version: N`, then each clause as `N. Heading` and its text, separated by blank lines (UTF-8, `\n`
line ends, surrounding spaces trimmed). Its fingerprint is SHA-256 in lowercase hex. The page shows the exact text and
recomputes the SHA-256 in the browser (Web Crypto); the sign button stays disabled unless it matches the server's.

**Signing** needs all of these, or it is refused:
1. the version being signed is the current one (`STALE_REVISION`);
2. the consent box is ticked (`CONSENT_REQUIRED`);
3. the typed name matches the account name, ignoring case and extra spaces (`NAME_MISMATCH`);
4. no clause is still "to discuss" (`STILL_TO_DISCUSS`);
5. the hash the browser sends equals the current text's hash (`TEXT_CHANGED`);
6. the person has not signed this version already (`ALREADY_SIGNED`).

The record keeps who signed, what they typed, the version, the hash and the time. Signing does not change the
version, so others' signatures stay valid. Status: *not signed* (none), *being signed* (some), *signed by everyone*.

**Any change clears every signature**: renaming, editing or removing a clause, marking one agreed or to discuss,
adding a clause, or rebuilding. The agreement records when and whose change cleared them, and the page says so.
Before editing a signed version, the page warns how many signatures the change will clear. A person can withdraw
their own signature.

## Local-train commute planner (B9, added 2026-12-21)

Replaces the old straight-line train estimate. Code: `RailNetwork` (plain Java), `RailNetworkService`, V17.

**Network.** 102 stations on 8 service patterns, stops in running order: Western (Churchgate–Virar); Central
(CSMT–Kalyan, CSMT–Karjat, CSMT–Kasara, modelled as far as Asangaon); Harbour (CSMT–Panvel, CSMT–Goregaon via
Vadala Road); Trans-Harbour (Thane–Vashi, Thane–Panvel). Station positions come from OpenStreetMap; the order is
ours. Dadar Central/Western and the two Jogeshwari stations are joined by interchange walks (5 and 3 min).
Not modelled: fast trains, Kasara beyond Asangaon, Dahanu, the Uran line, Vasai–Diva–Panvel, metro, monorail.

**Graph.** A node is "on line L at station S". Edges: ride to the next or previous stop of L; change to
another line at the same station (`change` minutes, default 6); interchange walk + `change` minutes.

**Hop time** (one stop to the next): a measured time if an administrator entered one for that stretch of track
(used by every line on it); otherwise the line's minutes per stop (default 2.5), but never faster than 45 km/h
between stops, so long gaps such as Mankhurd–Vashi (7 km, about 10 min) or Badlapur–Vangani take longer.

**Search: multi-source Dijkstra.** Sources: up to 3 stations nearest the listing within the walking limit (default
25 min), each costing walk + first wait (default 8 min). Targets: up to 3 stations nearest the college within the
walking limit, each adding the walk from the station. The cheapest total wins. A journey must ride at least one hop
and end at a different station from where it started, so "walk to a station and walk away" or "one stop out and
back" never counts. Ties between parallel lines prefer the main line (a 0.0001-minute preference per line rank).
A journey with under 2 km of rail is not offered (walking or an auto is better).

**Output.** Legs ("Central line towards Mumbai CSMT, Ghatkopar → Matunga, 4 stops, 13 min"), changes with their
minutes, total minutes and rail km. Rail km (sum of the straight lines between consecutive stops along the path)
picks the monthly-pass fare slab. Example: from Thane to VJTI is the Central line to Matunga; from Virar it is the
Western line, then a change at Mahim to the Harbour line for Vadala Road or King's Circle.

**Admin.** `/admin/rail`: first wait, change time, longest walk; minutes per stop per line; a measured time for any
stretch between two neighbouring stations (or back to the estimate). Changes apply at once (the network is cached
and rebuilt after each change is committed).

**Limits.** Every time is an estimate until measured; there is no timetable, so the wait is an average, and fast
trains (often quicker for long trips) are ignored. Pass fares still need an official source (T21).

