// TypeScript shapes of the backend's JSON. Keep in sync with the Java records they mirror.

export type Role = "STUDENT" | "OWNER" | "ADMIN";
export type AccountStatus = "ACTIVE" | "SUSPENDED";

/** AccountDtos.UserResponse */
export type CurrentUser = {
  id: number;
  email: string;
  displayName: string;
  phone: string | null;
  role: Role;
  /** B4: the person has confirmed their email address. */
  emailVerified: boolean;
};

/** CollegeController.CollegeResponse */
export type College = {
  id: number;
  name: string;
  shortName: string;
  address: string;
  city: string;
  latitude: number;
  longitude: number;
};

export type Gender = "FEMALE" | "MALE" | "OTHER";

/** StudentProfileController.StudentProfileResponse */
export type StudentProfile = {
  collegeId: number | null;
  collegeName: string | null;
  course: string | null;
  yearOfStudy: number | null;
  gender: Gender | null;
};

export type OwnerType = "INDIVIDUAL" | "PG_OPERATOR" | "HOSTEL_OPERATOR";
export type VerificationStatus = "UNVERIFIED" | "PENDING" | "VERIFIED" | "REJECTED";

/** OwnerProfileController.OwnerProfileResponse */
export type OwnerProfile = {
  ownerType: OwnerType;
  businessName: string | null;
  verificationStatus: VerificationStatus;
};

/** AdminUserService.AdminUserView */
export type AdminUser = {
  id: number;
  email: string;
  displayName: string;
  role: Role;
  status: AccountStatus;
  statusReason: string | null;
  createdAt: string;
  lastLoginAt: string | null;
  /** Texts refused for abusive language in the last 30 days (B13); null when none. */
  language: { count: number; lastAt: string; areas: string[]; maskedTerms: string[] } | null;
};

/** common.web.PageResponse */
export type Page<T> = {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
};

// ---------------- Listings (ListingDtos.java) ----------------

export type ListingStatus =
  | "DRAFT"
  | "PENDING_VERIFICATION"
  | "CHANGES_REQUESTED"
  | "PUBLISHED_AVAILABLE"
  | "PUBLISHED_UNAVAILABLE"
  | "SUSPENDED"
  | "REJECTED";
export type PropertyType = "PG" | "HOSTEL" | "FLAT" | "ROOM";
export type GenderPolicy = "ANY" | "FEMALE_ONLY" | "MALE_ONLY";
export type RoomType = "SINGLE" | "DOUBLE" | "TRIPLE" | "DORMITORY";
export type ChargeType = "ELECTRICITY" | "MAINTENANCE" | "FOOD" | "WIFI" | "WATER" | "OTHER";
export type ChargeFrequency = "MONTHLY" | "ONE_TIME";

export type RoomView = {
  id: number;
  roomType: RoomType;
  sharingCapacity: number;
  monthlyRent: number;
  securityDeposit: number | null;
  bedsTotal: number;
  bedsAvailable: number;
  availabilityUpdatedAt: string | null;
  /** B15: when a full room type expects its next free bed (ISO date), or null. */
  nextFreeOn: string | null;
};

/** B15: null when the listing does not take short stays. */
export type ShortStay = { nightlyRate: number; minNights: number };

export type ChargeView = {
  chargeType: ChargeType;
  description: string | null;
  amount: number;
  frequency: ChargeFrequency;
  mandatory: boolean;
};

/** available: null = the owner has not said. */
/** note: the owner's condition on this answer, e.g. "Geyser 6–9 am only" (null when none). */
export type AmenityView = { amenityId: number; code: string; name: string; core: boolean; available: boolean | null; note: string | null };
export type ImageView = { id: number; url: string; width: number; height: number };
export type StatusChangeView = {
  fromStatus: ListingStatus | null;
  toStatus: ListingStatus;
  reason: string | null;
  at: string;
  actorRole: Role | null;
};

export type ListingDetail = {
  id: number;
  title: string;
  description: string | null;
  propertyType: PropertyType;
  genderPolicy: GenderPolicy;
  addressLine: string | null;
  locality: string | null;
  city: string;
  pincode: string | null;
  latitude: number | null;
  longitude: number | null;
  status: ListingStatus;
  statusReason: string | null;
  submittedAt: string | null;
  publishedAt: string | null;
  lastConfirmedAt: string | null;
  sampleData: boolean;
  rooms: RoomView[];
  charges: ChargeView[];
  amenities: AmenityView[];
  images: ImageView[];
  missingForSubmission: string[];
  ownerCanEdit: boolean;
  history: StatusChangeView[];
  shortStay: ShortStay | null;
  /** B7: when CampusNest staff prepared this listing for the owner; null otherwise. */
  preparedByCampusNestAt: string | null;
};

export type ListingSummary = {
  id: number;
  title: string;
  locality: string | null;
  status: ListingStatus;
  statusReason: string | null;
  minimumRent: number | null;
  roomTypes: number;
  images: number;
  updatedAt: string;
};

export type AdminListingSummary = {
  id: number;
  title: string;
  locality: string | null;
  status: ListingStatus;
  ownerName: string;
  ownerVerification: VerificationStatus;
  minimumRent: number | null;
  submittedAt: string | null;
  updatedAt: string;
};

export type OwnerInfo = {
  id: number;
  displayName: string;
  email: string;
  phone: string | null;
  ownerType: OwnerType | null;
  businessName: string | null;
  verificationStatus: VerificationStatus;
};

export type AdminListingDetail = { listing: ListingDetail; owner: OwnerInfo };

/** The listing fields every read-only listing view needs (shared by owner, admin and public pages). */
export type ListingContent = Pick<
  ListingDetail,
  | "title" | "description" | "propertyType" | "genderPolicy" | "addressLine" | "locality" | "city" | "pincode"
  | "latitude" | "longitude" | "lastConfirmedAt" | "sampleData" | "rooms" | "charges" | "amenities" | "images"
  | "shortStay"
>;

// ---------------- Public discovery (PublicListingDtos.java) ----------------

export type Freshness = "FRESH" | "AGING" | "STALE";
export type SortOrder = "RENT_ASC" | "DISTANCE_ASC" | "RECENTLY_CONFIRMED";

export type ListingCard = {
  id: number;
  title: string;
  locality: string | null;
  propertyType: PropertyType;
  genderPolicy: GenderPolicy;
  fromRent: number;
  roomTypes: RoomType[];
  bedsAvailable: number;
  latitude: number;
  longitude: number;
  distanceKm: number | null;
  coverImageUrl: string | null;
  freshness: Freshness;
  /** Main amenities the owner confirmed are not available. */
  notAvailable: string[];
  lastConfirmedAt: string | null;
  ownerVerification: VerificationStatus;
  sampleData: boolean;
};

export type PublicListingDetail = ListingContent & {
  id: number;
  status: ListingStatus;
  publishedAt: string | null;
  freshness: Freshness;
  owner: { displayName: string; ownerType: OwnerType | null; businessName: string | null; verificationStatus: VerificationStatus };
};

// ---------------- Preferences & recommendations (Phase 5) ----------------

export type TravelMode = "ANY" | "WALK" | "AUTO_RICKSHAW" | "BUS" | "LOCAL_TRAIN";

export type Preferences = {
  /** Total monthly budget; the sum of rentBudget and billsBudget when those are set. */
  budgetMax: number;
  rentBudget: number | null;
  billsBudget: number | null;
  maxCommuteMinutes: number;
  commuteMode: TravelMode;
  roomChoices: RoomType[];
  mustHaveAmenities: string[];
  niceToHaveAmenities: string[];
  updatedAt?: string;
};

export type CommuteEstimate = { mode: TravelMode; distanceKm: number; minutes: number; approximate: boolean; method: string };
export type ScoreComponent = { key: string; label: string; weight: number; score: number; explanation: string };
export type Exclusion = "FULL" | "GENDER_POLICY" | "OVER_BUDGET";

export type SuitabilityResult = {
  eligible: boolean;
  exclusions: Exclusion[];
  bestRoomId: number | null;
  bestRoomType: RoomType | null;
  monthlyCost: number | null;
  /** The two parts of monthlyCost: rent, and compulsory monthly bills. */
  monthlyRent: number | null;
  monthlyBills: number | null;
  totalScore: number | null;
  band: string | null;
  components: ScoreComponent[];
  dataCompleteness: number;
  notes: string[];
  commute: CommuteEstimate | null;
};

export type RecommendedListing = {
  listingId: number;
  title: string;
  locality: string | null;
  propertyType: PropertyType;
  genderPolicy: GenderPolicy;
  coverImageUrl: string | null;
  sampleData: boolean;
  ownerVerification: VerificationStatus;
  result: SuitabilityResult;
};

export type Recommendations = {
  items: RecommendedListing[];
  excludedByReason: Record<string, number>;
  /** Pareto frontier: no other recommendation is both cheaper and quicker to reach. */
  bestValueIds: number[];
  collegeShortName: string;
  generatedAt: string;
};

// ---------------- Comparison (Phase 6) ----------------

export type CommuteOption = {
  mode: TravelMode;
  available: boolean;
  minutes: number;
  distanceKm: number;
  monthlyCost: number | null;
  costNote: string;
  method: string | null;
  unavailableReason: string | null;
  /** B9: the train route, leg by leg (local train only). */
  trainJourney: RailJourney | null;
};

// ---------------- Local-train planner (B9) ----------------

export type RailLeg = {
  lineCode: string;
  lineName: string;
  towards: string;
  fromStation: string;
  toStation: string;
  stops: number;
  minutes: number;
  km: number;
  changeMinutesBefore: number;
};

export type RailJourney = {
  fromStation: string;
  toStation: string;
  walkToStationMinutes: number;
  waitMinutes: number;
  legs: RailLeg[];
  walkFromStationMinutes: number;
  railKm: number;
};

export type NearbyStation = { name: string; distanceKm: number; walkMinutes: number; lines: string[] };

export type RailSettings = { firstWaitMinutes: number; changeMinutes: number; maxWalkMinutes: number };

export type RailAdmin = {
  settings: RailSettings;
  lines: {
    code: string;
    name: string;
    minutesPerStop: number;
    stops: { stationId: number; station: string; minutesToNext: number | null; measured: boolean }[];
  }[];
};

export type ComparedListing = {
  listingId: number;
  title: string;
  locality: string | null;
  sampleData: boolean;
  roomType: RoomType;
  monthlyRent: number;
  securityDeposit: number | null;
  compulsoryMonthlyCharges: number;
  optionalMonthlyCharges: number;
  oneTimeCharges: number;
  straightLineKm: number;
  commuteOptions: CommuteOption[];
  suggestedMode: TravelMode | null;
  estimatedMonthlyTotal: number | null;
  totalNote: string;
};

export type Comparison = {
  items: ComparedListing[];
  /** Pareto-frontier listing ids for "SUGGESTED" and each travel mode. */
  bestValueByMode: Record<string, number[]>;
  daysPerMonth: number;
  maxCommuteMinutes: number;
  collegeShortName: string;
  generatedAt: string;
};

export type FareRuleView = {
  id: number;
  mode: TravelMode;
  kind: "PER_TRIP_METERED" | "PER_TRIP_SLAB" | "MONTHLY_PASS_SLAB";
  upToKm: number | null;
  baseFare: number;
  baseKm: number | null;
  perKm: number | null;
  description: string;
  sourceName: string;
  sourceUrl: string | null;
  effectiveFrom: string;
};

// ---------------- Roommates (Phase 7) ----------------

export type SleepSchedule = "EARLY" | "REGULAR" | "LATE";
export type Smoking = "NON_SMOKER" | "OUTDOOR_SMOKER" | "SMOKER";
export type StudyEnvironment = "QUIET" | "MODERATE" | "LIVELY";
export type FoodPreference = "VEG" | "EGGETARIAN" | "NON_VEG" | "VEGAN" | "NO_PREFERENCE";
export type SharingSize = "ONE_ROOMMATE" | "TWO_OR_MORE" | "EITHER";

export type RoommateProfile = {
  discoverable: boolean;
  budgetMin: number;
  budgetMax: number;
  preferredLocalities: string[];
  anywhereNearCollege: boolean;
  sleepSchedule: SleepSchedule;
  smoking: Smoking;
  cannotLiveWithSmoker: boolean;
  studyEnvironment: StudyEnvironment;
  cleanliness: number;
  guests: number;
  foodPreference: FoodPreference | null;
  sharingSize: SharingSize;
  sameGenderOnly: boolean;
  about: string | null;
};

export type PersonPreview = {
  userId: number;
  shortName: string;
  college: string | null;
  course: string | null;
  yearOfStudy: number | null;
  about: string | null;
  sleepSchedule: SleepSchedule;
  studyEnvironment: StudyEnvironment;
  cleanliness: number;
  guests: number;
  smoking: Smoking;
  foodPreference: FoodPreference | null;
  sharingSize: SharingSize;
  preferredLocalities: string[];
  anywhereNearCollege: boolean;
};

export type Compatibility = {
  compatible: boolean;
  dealbreakers: string[];
  percent: number | null;
  factors: { key: string; label: string; weight: number; score: number }[];
  matches: string[];
  differences: string[];
  summary: string | null;
  factorsUsed: number;
  factorsTotal: number;
  budgetOverlap: string | null;
};

export type Relationship = "NONE" | "REQUEST_SENT" | "REQUEST_RECEIVED" | "CONNECTED";
export type MatchView = { person: PersonPreview; compatibility: Compatibility; relationship: Relationship; requestId: number | null };
export type RoommateRequestView = {
  id: number;
  direction: "SENT" | "RECEIVED";
  status: "PENDING" | "ACCEPTED" | "DECLINED" | "WITHDRAWN";
  message: string | null;
  createdAt: string;
  person: PersonPreview | null;
};
export type ConnectionView = {
  requestId: number;
  userId: number;
  displayName: string;
  email: string;
  phone: string | null;
  college: string | null;
  course: string | null;
  connectedAt: string;
};

// ---------------- Households / group matching (B17) ----------------

export type GroupFit = {
  compatible: boolean;
  percent: number | null;
  averagePercent: number | null;
  weakestPercent: number | null;
  weakestMember: string | null;
  dealbreakers: string[];
  /** Not scored, but worth knowing (e.g. you asked for one roommate; this would be three people). */
  notes: string[];
  members: { person: PersonPreview; result: Compatibility }[];
};
export type HouseholdRequestStatus = "PENDING" | "ACCEPTED" | "DECLINED" | "WITHDRAWN" | "CANCELLED";
export type HouseholdSummary = {
  id: number;
  name: string;
  locality: string | null;
  rentPerPerson: number | null;
  openSpots: number;
  about: string | null;
  memberCount: number;
};
export type HouseholdMember = {
  userId: number;
  displayName: string;
  email: string;
  phone: string | null;
  college: string | null;
  course: string | null;
  yearOfStudy: number | null;
  joinedAt: string;
  me: boolean;
};
export type HouseholdJoinRequest = {
  id: number;
  applicant: PersonPreview;
  message: string | null;
  createdAt: string;
  fit: GroupFit;
  votes: { memberId: number; memberName: string; approve: boolean | null }[];
  myVote: boolean | null;
};
export type HouseholdView = {
  id: number;
  name: string;
  locality: string | null;
  rentPerPerson: number | null;
  openSpots: number;
  about: string | null;
  members: HouseholdMember[];
  joinRequests: HouseholdJoinRequest[];
  invites: { id: number; inviteeName: string; invitedByName: string | null; createdAt: string }[];
  invitable: { userId: number; displayName: string }[];
  updatedAt: string;
};
export type HouseholdMatch = { household: HouseholdSummary; fit: GroupFit; myRequestStatus: HouseholdRequestStatus | null; myRequestId: number | null };
export type HouseholdInvite = { id: number; household: HouseholdSummary; invitedByName: string | null; message: string | null; createdAt: string; fit: GroupFit | null };
export type MyHouseholdRequest = {
  id: number;
  household: HouseholdSummary;
  status: HouseholdRequestStatus;
  approvals: number;
  membersNeeded: number;
  createdAt: string;
  decidedAt: string | null;
};

// ---------------- Anticipated-conflict simulator (B20) ----------------

export type SimState = "ASLEEP" | "OUT" | "STUDYING" | "HOME" | "GUESTS" | "NOISY";
export type SimRisk = "NONE" | "LOW" | "MEDIUM" | "HIGH";
export type SimCategory = "SLEEP" | "STUDY" | "GUESTS" | "MORNING" | "CLEANING" | "KITCHEN" | "SMOKING";
export type SimHour = { day: number; hour: number; a: SimState; b: SimState; clash: SimCategory | null; severe: boolean };
export type SimCategoryResult = {
  category: SimCategory;
  label: string;
  risk: SimRisk;
  total: number;
  measure: string;
  examples: { when: string; text: string }[];
  explanation: string;
  suggestion: string | null;
};
export type Simulation = {
  nameA: string;
  nameB: string;
  overall: SimRisk;
  categories: SimCategoryResult[];
  week: SimHour[];
  assumptions: string[];
};
export type SimulationView = { other: PersonPreview; whatIfApplied: boolean; simulation: Simulation };

// ---------------- Roommate agreements (B18) ----------------

export type ClauseCategory =
  | "RENT" | "QUIET_HOURS" | "STUDY" | "GUESTS" | "CLEANING" | "KITCHEN" | "SMOKING" | "MORNING"
  | "BELONGINGS" | "SAFETY" | "MOVING_OUT" | "DISAGREEMENTS" | "CUSTOM";
export type AgreementClause = {
  id: number;
  position: number;
  category: ClauseCategory;
  title: string;
  text: string;
  basis: string | null;
  needsDiscussion: boolean;
  edited: boolean;
};
export type Agreement = {
  id: number;
  title: string;
  revision: number;
  household: { id: number; name: string } | null;
  parties: { userId: number; displayName: string; signed: boolean }[];
  clauses: AgreementClause[];
  toDiscuss: number;
  membersChanged: boolean;
  updatedByName: string | null;
  createdAt: string;
  updatedAt: string;
  // B19 e-signature
  status: AgreementStatus;
  /** The exact text that is signed; textHash is its SHA-256 (hex). */
  canonicalText: string;
  textHash: string;
  signatures: AgreementSignature[];
  signedByMe: boolean;
  signaturesClearedAt: string | null;
  signaturesClearedByName: string | null;
};
export type AgreementStatus = "DRAFT" | "SIGNING" | "SIGNED";
export type AgreementSignature = { userId: number; displayName: string; typedName: string; revision: number; textHash: string; signedAt: string };
export type AgreementSummary = { id: number; title: string; partyNames: string[]; toDiscuss: number; status: AgreementStatus; updatedAt: string };

// ---------------- Trust: reviews, reports, verification (Phase 8) ----------------

export type ReviewView = { id: number; reviewerName: string; rating: number; comment: string | null; createdAt: string; stayVerified: boolean };
export type ListingReviews = { count: number; average: number | null; reviews: ReviewView[] };
export type OwnReview = { id: number; rating: number; comment: string | null; visible: boolean; updatedAt: string };
export type MyReview = { eligible: boolean; reason: string | null; review: OwnReview | null };

export type ReportTarget = "LISTING" | "REVIEW" | "USER";
export type ReportReason = "FAKE_LISTING" | "WRONG_INFORMATION" | "UNSAFE" | "SPAM" | "HARASSMENT" | "INAPPROPRIATE" | "OTHER";
export type ReportView = {
  id: number;
  targetType: ReportTarget;
  targetId: number;
  targetSummary: string;
  reason: ReportReason;
  details: string | null;
  reporterName: string;
  status: "OPEN" | "UPHELD" | "DISMISSED";
  resolutionNote: string | null;
  createdAt: string;
  resolvedAt: string | null;
};

export type VerificationMethod = "PHONE_CALL" | "VIDEO_CALL" | "IN_PERSON_VISIT" | "DOCUMENT_SEEN_NOT_STORED" | "OTHER";
export type OwnerVerificationView = {
  ownerId: number;
  displayName: string;
  email: string;
  phone: string | null;
  ownerType: OwnerType | null;
  businessName: string | null;
  status: VerificationStatus;
  requestedAt: string | null;
  listingCount: number;
  history: { decision: "VERIFIED" | "REJECTED" | "REVOKED"; method: VerificationMethod; notes: string; reviewer: string; at: string }[];
};

export type AdminOverview = { listingsAwaitingReview: number; openReports: number; ownerVerificationRequests: number };

// ---------------- Engagement (engagement package) ----------------

export type SavedListingView = {
  listingId: number;
  title: string;
  locality: string | null;
  available: boolean;
  status: ListingStatus | null;
  savedAt: string;
};

export type MessageView = { id: number; fromMe: boolean; senderName: string; body: string; at: string };

export type EnquiryView = {
  id: number;
  listingId: number;
  listingTitle: string;
  listingLocality: string | null;
  myRole: "STUDENT" | "OWNER";
  otherName: string;
  otherEmail: string | null;
  otherPhone: string | null;
  iShareContact: boolean;
  messages: MessageView[];
  lastMessageAt: string;
};

export type EnquirySummary = {
  id: number;
  listingId: number;
  listingTitle: string;
  otherName: string;
  lastMessage: string;
  waitingForMyReply: boolean;
  messageCount: number;
  lastMessageAt: string;
};

export const ROLE_LABELS: Record<Role, string> = {
  STUDENT: "Student",
  OWNER: "Property owner",
  ADMIN: "Administrator",
};

// ---------------- Gap-stay planner (B15, GapStayService.java) ----------------

export type GapStayOption = {
  listingId: number;
  title: string;
  locality: string | null;
  genderPolicy: GenderPolicy;
  nightlyRate: number;
  minNights: number;
  nights: number;
  totalCost: number;
  freeRoomTypes: RoomType[];
  commuteMinutes: number | null;
  commuteMethod: string | null;
  /** Straight-line km to the place the student is waiting for (0 = same building); null without a target. */
  kmToTarget: number | null;
  sampleData: boolean;
  cheapest: boolean;
  quickest: boolean;
};

export type GapStayPlan = {
  arriveOn: string;
  moveInOn: string | null;
  nights: number;
  target: {
    listingId: number;
    title: string;
    locality: string | null;
    roomId: number;
    roomType: RoomType;
    bedsAvailable: number;
    nextFreeOn: string | null;
  } | null;
  noGapNeeded: boolean;
  options: GapStayOption[];
  excludedByReason: Record<string, number>;
  collegeShortName: string;
};

// ---------------- Failure recovery (B16, RecoveryService.java) ----------------

export type RecoveryAlert = {
  listingId: number;
  title: string;
  locality: string | null;
  kind: "FULL" | "NO_LONGER_LISTED";
  since: string | null;
  saved: boolean;
  enquiryId: number | null;
  nextFreeOn: string | null;
};

export type RecoveryAlternatives = {
  failed: { listingId: number; title: string; locality: string | null; monthlyCost: number | null; stillListed: boolean } | null;
  items: {
    listing: RecommendedListing;
    kmFromFailed: number | null;
    /** This place's monthly cost minus the failed place's; negative = cheaper. */
    costDifference: number | null;
    alreadyContacted: boolean;
    takesShortStays: boolean;
  }[];
  collegeShortName: string;
};

export type UrgentSendResult = { listingId: number; title: string | null; sent: boolean; enquiryId: number | null; error: string | null };

/** B8: a place from address search or from the map pin (OpenStreetMap data). */
export type Place = {
  label: string | null;
  addressLine: string | null;
  locality: string | null;
  pincode: string | null;
  latitude: number;
  longitude: number;
};

/** B3/B4: an email in the outbox (admin). body is null when real email is sent. */
export type OutboxEmail = {
  id: number;
  to: string;
  subject: string;
  body: string | null;
  purpose: string;
  createdAt: string;
  sentAt: string | null;
  failure: string | null;
};

/** B7: a listing CampusNest staff prepared for an owner (admin list). */
export type AssistedListing = {
  id: number;
  title: string;
  status: ListingStatus;
  ownerName: string;
  ownerEmail: string;
  preparedAt: string;
  preparedBy: string | null;
  consentNote: string;
  staffCanEdit: boolean;
};
