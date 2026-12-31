/**
 * dB Meter – Sound Level (Web Edition)
 * Read-only third-party Noise-Planet / NoiseCapture HTTP Range ZIP reader.
 * Zero user noise or coordinate uploads. Never fabricates missing readings.
 *
 * Data source: https://data.noise-planet.org/dump/India.zip (ODbL 1.0 / DbCL 1.0)
 */

export const INDIA_ZIP_URL = 'https://data.noise-planet.org/dump/India.zip';
export const NOISE_PLANET_DATA_PAGE = 'https://noise-planet.org/noisecapture_data.html';

// Known fallback archive length when nginx omits Access-Control-Expose-Headers for Content-Length/Content-Range.
const INDIA_KNOWN_SIZE = 65_241_436;
const TAIL_READ_BYTES = 65_536;
const MAX_COMPRESSED_BYTES = 4 * 1024 * 1024;
const MAX_UNCOMPRESSED_BYTES = 18 * 1024 * 1024;
const MAX_FEATURES = 1_500;

export const CITY_COORDS = {
  'Kolkata': [88.3639, 22.5726],
  'Mumbai City': [72.8777, 19.0760],
  'Bangalore': [77.5946, 12.9716],
  'Delhi': [77.2090, 28.6139],
  'Chennai': [80.2707, 13.0827],
  'Hyderabad': [78.4867, 17.3850],
  'Pune': [73.8567, 18.5204]
};

const INDIA_CITY_ALIASES = {
  bengaluru: 'bangalore',
  'new delhi': 'delhi',
  bombay: 'mumbai',
  calcutta: 'kolkata',
  madras: 'chennai',
  gurugram: 'gurgaon'
};

export function laeqColor(db) {
  if (!Number.isFinite(db)) return '#64748b';
  if (db < 45) return '#00b8c9';
  if (db < 60) return '#22c55e';
  if (db < 75) return '#eab308';
  if (db < 90) return '#f97316';
  return '#ef4444';
}

function u16(view, offset) {
  return view.getUint16(offset, true);
}

function u32(view, offset) {
  return view.getUint32(offset, true);
}

function decodeDosDate(dosDate) {
  if (!dosDate) return '';
  const day = dosDate & 0x1f;
  const month = (dosDate >> 5) & 0x0f;
  const year = ((dosDate >> 9) & 0x7f) + 1980;
  if (month < 1 || month > 12 || day < 1 || day > 31) return '';
  return `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
}

function parseEntryMetadata(fileName) {
  if (!fileName || fileName.includes('..') || fileName.includes('\\') || fileName.startsWith('/')) {
    return null;
  }
  const lower = fileName.toLowerCase();
  let kind = null;
  let suffix = '';
  if (lower.endsWith('.areas.geojson')) {
    kind = 'areas';
    suffix = '.areas.geojson';
  } else if (lower.endsWith('.tracks.geojson')) {
    kind = 'tracks';
    suffix = '.tracks.geojson';
  } else {
    return null;
  }

  const slashIdx = fileName.lastIndexOf('/');
  const baseWithSuffix = slashIdx >= 0 ? fileName.slice(slashIdx + 1) : fileName;
  const base = baseWithSuffix.slice(0, -suffix.length);
  const parts = base.split('_');
  const country = (parts[0] || '').trim();
  if (!country) return null;
  const stateName = (parts[1] || '').trim();
  const districtName = parts.length > 2 ? parts.slice(2).join(' ').trim() : '';
  const regionDisplayName = districtName && stateName
    ? `${districtName}, ${stateName}`
    : (districtName || stateName || country);

  return { country, stateName, districtName, regionDisplayName, kind };
}

function parseEndOfCentralDirectory(bytes) {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const minPos = Math.max(0, bytes.length - 65557);
  for (let i = bytes.length - 22; i >= minPos; i--) {
    if (u32(view, i) === 0x06054b50) {
      const cdSize = u32(view, i + 12);
      const cdOffset = u32(view, i + 16);
      if (cdSize > 0 && cdSize < 16 * 1024 * 1024) {
        return { size: cdSize, offset: cdOffset };
      }
    }
  }
  return null;
}

function parseCentralDirectory(bytes) {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const decoder = new TextDecoder('utf-8');
  const entries = [];
  let pos = 0;

  while (pos + 46 <= bytes.length) {
    if (u32(view, pos) !== 0x02014b50) break;
    const compressionMethod = u16(view, pos + 10);
    const modDate = u16(view, pos + 14);
    const compressedSize = u32(view, pos + 20);
    const uncompressedSize = u32(view, pos + 24);
    const nameLen = u16(view, pos + 28);
    const extraLen = u16(view, pos + 30);
    const commentLen = u16(view, pos + 32);
    const localHeaderOffset = u32(view, pos + 42);

    const nameStart = pos + 46;
    const nextPos = nameStart + nameLen + extraLen + commentLen;
    if (nextPos > bytes.length) break;

    const fileName = decoder.decode(bytes.subarray(nameStart, nameStart + nameLen));
    const meta = parseEntryMetadata(fileName);
    if (meta && (compressionMethod === 0 || compressionMethod === 8)) {
      entries.push({
        fileName,
        ...meta,
        compressionMethod,
        compressedSize,
        uncompressedSize,
        localHeaderOffset,
        entryDate: decodeDosDate(modDate)
      });
    }
    pos = nextPos;
  }
  return entries;
}

function parseLocalDataOffset(bytes, localHeaderOffset) {
  if (bytes.length < 30) return null;
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  if (u32(view, 0) !== 0x04034b50) return null;
  const nameLen = u16(view, 26);
  const extraLen = u16(view, 28);
  return localHeaderOffset + 30 + nameLen + extraLen;
}

async function decompressEntry(payloadBytes, compressionMethod) {
  if (compressionMethod === 0) {
    if (payloadBytes.byteLength > MAX_UNCOMPRESSED_BYTES) {
      throw new Error('Uncompressed entry exceeds safety limit.');
    }
    return payloadBytes;
  }
  if (typeof DecompressionStream !== 'function') {
    throw new Error('This browser lacks DecompressionStream support for live ZIP reading.');
  }

  const stream = new Blob([payloadBytes]).stream().pipeThrough(new DecompressionStream('deflate-raw'));
  const reader = stream.getReader();
  const chunks = [];
  let total = 0;

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    total += value.byteLength;
    if (total > MAX_UNCOMPRESSED_BYTES) {
      try { await reader.cancel(); } catch (_) {}
      throw new Error('Decompressed GeoJSON exceeds safety limit.');
    }
    chunks.push(value);
  }

  const out = new Uint8Array(total);
  let offset = 0;
  for (const chunk of chunks) {
    out.set(chunk, offset);
    offset += chunk.byteLength;
  }
  return out;
}

async function fetchRange(url, start, end, signal) {
  if (!url.startsWith('https://')) {
    throw new Error('Only HTTPS endpoints are permitted.');
  }
  // Using a simple Range header avoids CORS preflight when permitted by Fetch safelist rules.
  const resp = await fetch(url, {
    method: 'GET',
    mode: 'cors',
    credentials: 'omit',
    headers: { Range: `bytes=${start}-${end}` },
    signal
  });
  if (resp.status !== 206 && resp.status !== 200) {
    const err = new Error(`Noise-Planet returned HTTP ${resp.status}.`);
    err.status = resp.status;
    throw err;
  }
  const buf = new Uint8Array(await resp.arrayBuffer());
  const contentRange = resp.headers.get('content-range');
  const lastModified = resp.headers.get('last-modified') || '';
  let totalBytes = null;
  if (contentRange) {
    const match = /\/(\d+)\s*$/.exec(contentRange);
    if (match) totalBytes = Number(match[1]);
  }
  if (resp.status === 200 && buf.byteLength > (end - start + 1024)) {
    throw new Error('Server ignored Range request and returned full archive.');
  }
  return { bytes: buf, totalBytes, lastModified };
}

function isValidCoord(lat, lon) {
  return Number.isFinite(lat) && Number.isFinite(lon) && lat >= -85 && lat <= 85 && lon >= -180 && lon <= 180;
}

function extractCentroid(geom) {
  if (!geom || !Array.isArray(geom.coordinates)) return null;
  if (geom.type === 'Point') {
    const [lon, lat] = geom.coordinates;
    return isValidCoord(lat, lon) ? [lon, lat] : null;
  }
  const ring = geom.type === 'Polygon'
    ? geom.coordinates[0]
    : (geom.type === 'MultiPolygon' ? geom.coordinates[0]?.[0] : null);
  if (!Array.isArray(ring) || ring.length < 3) return null;

  let sumLat = 0, sumLon = 0, count = 0;
  const first = ring[0];
  for (let i = 0; i < ring.length; i++) {
    const pt = ring[i];
    if (!Array.isArray(pt) || !isValidCoord(pt[1], pt[0])) continue;
    const isClosing = i === ring.length - 1 && count > 0 && pt[0] === first[0] && pt[1] === first[1];
    if (!isClosing) {
      sumLon += pt[0];
      sumLat += pt[1];
      count++;
    }
  }
  return count > 0 ? [sumLon / count, sumLat / count] : null;
}

function parseGeoJsonFeatures(jsonText, entry) {
  const root = JSON.parse(jsonText);
  const rawFeatures = Array.isArray(root?.features) ? root.features : [];
  const normalized = [];

  for (let i = 0; i < rawFeatures.length && normalized.length < MAX_FEATURES; i++) {
    const feat = rawFeatures[i];
    const props = feat?.properties;
    const geom = feat?.geometry;
    if (!props || !geom) continue;

    const centroid = extractCentroid(geom);
    if (!centroid) continue;

    const rawLaeq = entry.kind === 'areas'
      ? (props.laeq ?? props.noise_level)
      : (props.noise_level ?? props.laeq);
    const laeqDb = Number(rawLaeq);
    if (!Number.isFinite(laeqDb) || laeqDb < 0 || laeqDb > 130) continue;

    const rawLa50 = props.la50;
    const la50Val = rawLa50 !== null && rawLa50 !== undefined ? Number(rawLa50) : NaN;
    const la50Db = Number.isFinite(la50Val) && la50Val >= 0 && la50Val <= 130 ? la50Val : null;

    const measureCount = entry.kind === 'areas'
      ? Math.max(1, Math.round(Number(props.measure_count) || 1))
      : Math.max(1, Math.round(Number(props.time_length) || 1));

    const firstEpoch = Number(
      entry.kind === 'areas'
        ? (props.first_measure_epoch || props.last_measure_epoch)
        : (props.time_epoch || props.time_gps_epoch)
    ) || null;
    const lastEpoch = Number(
      entry.kind === 'areas'
        ? (props.last_measure_epoch || firstEpoch)
        : firstEpoch
    ) || null;

    const firstIso = String(
      entry.kind === 'areas'
        ? (props.first_measure_ISO_8601 || props.last_measure_ISO_8601 || '')
        : (props.time_ISO8601 || props.time_gps_ISO8601 || '')
    ).trim() || null;
    const lastIso = String(
      entry.kind === 'areas'
        ? (props.last_measure_ISO_8601 || firstIso || '')
        : (firstIso || '')
    ).trim() || null;

    const id = entry.kind === 'areas'
      ? (props.cell_q !== undefined && props.cell_r !== undefined ? `area_${props.cell_q}_${props.cell_r}` : `area_${i}`)
      : (props.track_uuid || (props.pk_track !== undefined ? `track_${props.pk_track}` : `track_${i}`));

    normalized.push({
      type: 'Feature',
      id: i,
      geometry: geom,
      properties: {
        id: String(id),
        kind: entry.kind,
        regionName: entry.regionDisplayName,
        laeqDb,
        la50Db,
        measureCount,
        firstEpoch,
        lastEpoch,
        firstIso,
        lastIso,
        centerLon: centroid[0],
        centerLat: centroid[1],
        color: laeqColor(laeqDb)
      }
    });
  }

  return normalized;
}

export function buildReport(title, features, datasetUpdateDate) {
  if (!features || features.length === 0) {
    return {
      title,
      avgLaeqDb: null,
      la50Db: null,
      la50IsExact: false,
      featureCount: 0,
      totalSeconds: 0,
      earliestIso: null,
      latestIso: null,
      datasetUpdateDate: datasetUpdateDate || 'Unknown',
      confidenceLabel: 'No data',
      confidenceDetail: 'No third-party noise measurements available for this area.'
    };
  }

  let totalWeight = 0;
  let energySum = 0;
  let la50Weight = 0;
  let la50Sum = 0;
  let la50Count = 0;
  let lastSingleLa50 = null;
  let totalSeconds = 0;
  let earliestEpoch = Infinity;
  let latestEpoch = -Infinity;
  let earliestIso = null;
  let latestIso = null;

  for (const feat of features) {
    const p = feat.properties;
    const w = Math.max(1, p.measureCount || 1);
    totalWeight += w;
    energySum += w * Math.pow(10, p.laeqDb / 10);
    totalSeconds += p.measureCount || 0;

    if (p.la50Db !== null && Number.isFinite(p.la50Db)) {
      la50Weight += w;
      la50Sum += w * p.la50Db;
      la50Count += 1;
      lastSingleLa50 = p.la50Db;
    }

    if (p.firstEpoch && p.firstEpoch < earliestEpoch) {
      earliestEpoch = p.firstEpoch;
      earliestIso = p.firstIso;
    } else if (!earliestIso && p.firstIso) {
      earliestIso = p.firstIso;
    }
    if (p.lastEpoch && p.lastEpoch > latestEpoch) {
      latestEpoch = p.lastEpoch;
      latestIso = p.lastIso;
    } else if (!latestIso && p.lastIso) {
      latestIso = p.lastIso;
    }
  }

  const avgLaeqDb = totalWeight > 0
    ? Math.max(0, Math.min(130, 10 * Math.log10(Math.max(energySum / totalWeight, 1e-12))))
    : null;
  const la50Db = la50Count === 1
    ? lastSingleLa50
    : (la50Weight > 0 ? la50Sum / la50Weight : null);

  let confidenceLabel = 'Low sample';
  let confidenceDetail = `Only ${totalSeconds} s of uncertified community measurements; interpret cautiously.`;
  if (totalSeconds >= 300) {
    confidenceLabel = 'Higher sample';
    confidenceDetail = `${totalSeconds} s of uncertified community measurements (historical).`;
  } else if (totalSeconds >= 30) {
    confidenceLabel = 'Moderate sample';
    confidenceDetail = `${totalSeconds} s of uncertified community measurements (historical).`;
  }

  return {
    title,
    avgLaeqDb,
    la50Db,
    la50IsExact: la50Count === 1,
    featureCount: features.length,
    totalSeconds,
    earliestIso,
    latestIso,
    datasetUpdateDate: datasetUpdateDate || 'Unknown',
    confidenceLabel,
    confidenceDetail
  };
}

export function matchEntries(entries, query, preferredKind = 'areas') {
  const raw = String(query || '').trim().toLowerCase();
  const normalized = INDIA_CITY_ALIASES[raw] || raw;
  const pool = entries.filter((e) => e.kind === preferredKind);
  if (!normalized) return pool.slice(0, 20);

  return pool
    .map((entry) => {
      const district = entry.districtName.toLowerCase();
      const state = entry.stateName.toLowerCase();
      let rank = 99;
      if (district === normalized) rank = 0;
      else if (district.startsWith(normalized)) rank = 1;
      else if (district.includes(normalized)) rank = 2;
      else if (state === normalized) rank = 3;
      else if (state.includes(normalized)) rank = 4;
      return rank < 99 ? { rank, entry } : null;
    })
    .filter(Boolean)
    .sort((a, b) => a.rank - b.rank || a.entry.regionDisplayName.localeCompare(b.entry.regionDisplayName))
    .map((x) => x.entry);
}

export class NoisePlanetClient {
  constructor() {
    this.index = null; // { totalBytes, datasetDate, entries }
    this.regionCache = new Map();
  }

  async loadIndex(forceRefresh = false, signal) {
    if (this.index && !forceRefresh) return this.index;

    const knownSize = this.index?.totalBytes || INDIA_KNOWN_SIZE;
    const tailStart = Math.max(0, knownSize - TAIL_READ_BYTES);
    const tailResp = await fetchRange(INDIA_ZIP_URL, tailStart, knownSize - 1, signal);
    const totalBytes = tailResp.totalBytes || knownSize;

    const pointer = parseEndOfCentralDirectory(tailResp.bytes);
    if (!pointer) {
      throw new Error('Could not locate ZIP Central Directory in Noise-Planet archive.');
    }

    const cdEnd = Math.min(totalBytes - 1, pointer.offset + pointer.size - 1);
    const cdResp = await fetchRange(INDIA_ZIP_URL, pointer.offset, cdEnd, signal);
    const entries = parseCentralDirectory(cdResp.bytes);
    if (entries.length === 0) {
      throw new Error('No GeoJSON datasets found inside India archive.');
    }

    const latestEntryDate = entries.reduce((max, e) => (e.entryDate > max ? e.entryDate : max), '');
    const datasetDate = tailResp.lastModified || cdResp.lastModified || latestEntryDate || 'Unknown';

    this.index = { totalBytes, datasetDate, entries };
    return this.index;
  }

  async loadCity(cityQuery, kind = 'areas', forceRefresh = false, signal) {
    const index = await this.loadIndex(forceRefresh, signal);
    const matches = matchEntries(index.entries, cityQuery, kind);
    if (matches.length === 0) {
      return {
        entry: null,
        features: [],
        datasetDate: index.datasetDate,
        collection: { type: 'FeatureCollection', features: [] },
        report: buildReport(cityQuery, [], index.datasetDate)
      };
    }

    const entry = matches[0];
    const cacheKey = `${entry.fileName}|${index.datasetDate}`;
    if (!forceRefresh && this.regionCache.has(cacheKey)) {
      return this.regionCache.get(cacheKey);
    }

    if (entry.compressedSize <= 0 || entry.compressedSize > MAX_COMPRESSED_BYTES) {
      throw new Error(`Dataset ${entry.regionDisplayName} exceeds browser download cap (${Math.round(entry.compressedSize / 1024)} KB).`);
    }

    const headerEnd = Math.min(index.totalBytes - 1, entry.localHeaderOffset + 64);
    const localResp = await fetchRange(INDIA_ZIP_URL, entry.localHeaderOffset, headerEnd, signal);
    const dataOffset = parseLocalDataOffset(localResp.bytes, entry.localHeaderOffset);
    if (dataOffset === null) {
      throw new Error(`Invalid local ZIP header for ${entry.regionDisplayName}.`);
    }

    const dataEnd = Math.min(index.totalBytes - 1, dataOffset + entry.compressedSize - 1);
    const payloadResp = await fetchRange(INDIA_ZIP_URL, dataOffset, dataEnd, signal);
    const rawBytes = await decompressEntry(payloadResp.bytes, entry.compressionMethod);
    const jsonText = new TextDecoder('utf-8').decode(rawBytes);
    const features = parseGeoJsonFeatures(jsonText, entry);

    const datasetDate = index.datasetDate !== 'Unknown' ? index.datasetDate : (entry.entryDate || 'Unknown');
    const result = {
      entry,
      features,
      datasetDate,
      collection: { type: 'FeatureCollection', features },
      report: buildReport(entry.regionDisplayName, features, datasetDate)
    };
    this.regionCache.set(cacheKey, result);
    return result;
  }
}
