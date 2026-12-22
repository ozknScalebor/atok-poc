export interface UserView {
  id: string;
  username: string;
  displayName: string;
  callSign: string | null;
  category: string;
  institutionId: string | null;
  teamId: string | null;
  roles: string[];
  licenseExpiresAt: string | null;
}

export interface LoginChallenge {
  challengeId: string;
  maskedPhone: string;
  expiresAt: string;
  devOtp: string | null;
}

export interface LoginResult {
  accessToken: string;
  expiresAt: string;
  user: UserView;
}

export interface Position {
  id: string;
  name: string;
  callSign: string | null;
  institutionId: string | null;
  institutionName: string | null;
  teamId: string | null;
  teamName: string | null;
  lat: number;
  lon: number;
  accuracyM: number | null;
  speedMps: number | null;
  headingDeg: number | null;
  batteryPct: number | null;
  recordedAt: string;
  online: boolean;
  distanceM?: number;
}

export type Geometry = GeoJSON.Geometry;

export interface Drawing {
  id: string;
  incidentId: string;
  name: string;
  kind: DrawingKind;
  geometry: Geometry;
  style: Record<string, unknown>;
  sourceParameters: Record<string, unknown> | null;
  shared: boolean;
  status: string;
  version: number;
  updatedBy: string;
  updatedAt: string;
}

export type DrawingKind = 'POINT' | 'LINE' | 'POLYGON' | 'CIRCLE' | 'ELLIPSE' | 'ARROW' | 'FREEHAND' | 'TEXT';

export interface SymbolDef {
  code: string;
  nameTr: string;
  nameEn: string;
  category: string;
  color: string;
  shape: string;
  glyph: string;
}

export interface SymbolSet {
  setId: string;
  version: string;
  symbols: SymbolDef[];
}

export interface SymbolPlacement {
  id: string;
  incidentId: string;
  symbolCode: string;
  symbolSetVersion: string;
  lat: number;
  lon: number;
  label: string | null;
  rotationDeg: number | null;
  status: string;
  version: number;
  updatedBy: string;
  updatedAt: string;
}

export interface Geofence {
  id: string;
  name: string;
  incidentId: string;
  geometry: Geometry;
  alertOnEnter: boolean;
  alertOnExit: boolean;
  active: boolean;
}

export interface Task {
  id: string;
  incidentId: string;
  taskType: string;
  title: string;
  description: string | null;
  status: string;
  assigneePersonnelId: string | null;
  assigneeTeamId: string | null;
  lat: number | null;
  lon: number | null;
  masterSystem: 'ATOK' | 'AYDES';
  sourceSystem: string;
  sourceId: string;
  version: number;
  updatedAt: string;
}

export interface Conversation {
  id: string;
  type: 'DIRECT' | 'GROUP';
  status: 'ACTIVE' | 'PENDING_APPROVAL' | 'REJECTED';
  peerId?: string;
  title: string;
  members: string[];
  lastMessageAt: string;
}

export interface Message {
  id: string;
  conversationId: string;
  senderId: string;
  senderName: string;
  clientMessageId: string;
  kind: string;
  body: string | null;
  mediaId: string | null;
  lat: number | null;
  lon: number | null;
  createdAt: string;
  status: 'SENT' | 'DELIVERED' | 'READ';
}

export interface Incident {
  commonIncidentId: string;
  title: string;
  type: string;
  status: string;
  startedAt: string;
  center: { type: 'Point'; coordinates: [number, number] };
  provinces: string[];
}

export interface Alert {
  kind: 'SOS' | 'GEOFENCE';
  id: string;
  personnelId: string;
  personnelName: string;
  geofenceName?: string;
  transition?: 'ENTER' | 'EXIT';
  lat: number;
  lon: number;
  note?: string;
  occurredAt: string;
}

export interface InteropStatus {
  outboundMode: 'DRY_RUN' | 'SEND';
  circuits: Record<string, string>;
  cache: {
    lastSync: Record<string, string>;
    lastError: Record<string, string>;
    institutions: number;
    incidents: number;
    symbols: number;
    cachedLayers: string[];
  };
  outbox: Record<string, Record<string, number>>;
}

export interface OutboxItem {
  id: string;
  productType: string;
  productId: string;
  commonIncidentId: string;
  version: number;
  lifecycleStatus: string;
  status: string;
  errors: string | null;
  attempts: number;
  createdAt: string;
}

export interface Device {
  id: string;
  userId: string;
  deviceId: string;
  platform: string;
  model: string;
  status: 'PENDING' | 'APPROVED' | 'REVOKED';
  createdAt: string;
}

export type SystemSettings = Record<string, number>;

export interface ChaosSettings {
  outage: boolean;
  latencyMs: number;
  errorRate: number;
}
