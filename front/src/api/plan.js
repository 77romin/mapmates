import http from './http'

/** 일정(B1~B6)과 장소 검색(B7). 이름 옆 주석은 API 명세서의 ID 다. */

export const planApi = {
  countries: () => http.get('/plans/countries'),
  list: (params) => http.get('/plans', { params }), // B1
  get: (planId) => http.get(`/plans/${planId}`), // B2
  create: (body) => http.post('/plans', body), // B3
  update: (planId, body) => http.put(`/plans/${planId}`, body), // B4
  remove: (planId) => http.delete(`/plans/${planId}`), // B5
  // 지도는 3초가 기준이다 (개발 컨벤션 8.4)
  route: (points) => http.post('/plans/route', { points }, { timeout: 3000 }), // B6
}

export const attractionApi = {
  search: (params, signal) => http.get('/attractions', { params, signal }), // B7
  // 앱의 인증 헤더가 붙는 http 인스턴스를 사용하지 않는다.
  async overseas(keyword, code, signal) {
    const url = new URL(import.meta.env.VITE_PHOTON_URL || 'https://photon.komoot.io/api/')
    url.search = new URLSearchParams({ q: keyword, countrycode: code, limit: '12', lang: 'en' })
    const response = await fetch(url, { signal, credentials: 'omit', referrerPolicy: 'no-referrer' })
    if (!response.ok) throw new Error('해외 장소 검색에 연결하지 못했어요.')
    const { features } = await response.json()
    const transport = new Set(['station', 'bus_stop', 'stop', 'train_station_entrance', 'platform', 'subway_entrance'])
    return features.filter(({ properties: p, geometry: g }) =>
      p.countrycode?.toUpperCase() === code && p.name && g.type === 'Point'
    ).map(({ properties: p, geometry: g }) => ({
      title: p.name.slice(0, 150), address: [p.street, p.city, p.state, p.country].filter(Boolean).join(', '),
      transit: transport.has(p.osm_value),
      lat: g.coordinates[1], lng: g.coordinates[0], osmId: p.osm_id ? p.osm_type + ':' + p.osm_id : null,
    }))
  },
}
