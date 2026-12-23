import test from 'node:test'
import assert from 'node:assert/strict'
import { placeNames, rankPlaces, uniquePlaces } from '../src/utils/placeSearch.js'

test('한글 자동완성은 공백을 무시하고 선택한 국가의 후보를 반환한다', async () => {
  assert.deepEqual(await placeNames('에펠', 'FR'), [['에펠탑', 'Eiffel Tower']])
  assert.deepEqual(await placeNames('도쿄타', 'JP'), [['도쿄 타워', 'Tokyo Tower']])
})

test('동명 정류장보다 명소를 우선하고 떨어진 지점과 다른 이름은 보존한다', () => {
  const tower = { title: 'Taipei 101', lat: 25.0338, lng: 121.5645 }
  const places = [
    { ...tower, transit: true, lng: 121.5659 },
    tower,
    { ...tower, title: 'Taipei101', lng: 121.5646 },
    { ...tower, lat: 25.3 },
    { ...tower, title: 'Taipei 101 Observatory' },
  ]
  const result = uniquePlaces(rankPlaces(places, ['타이베이 101', 'Taipei 101']))
  assert.equal(result.length, 3)
  assert.equal(result[0].title, '타이베이 101')
  assert.equal(result[0].lng, tower.lng)
  assert.equal(result[1].lat, 25.3)
  assert.equal(result[2].title, 'Taipei 101 Observatory')
})

test('동일한 지도 객체와 좌표 없는 결과를 제외한다', () => {
  const place = { title: '경복궁', lat: 37.58, lng: 126.97, osmId: 'W123' }
  assert.deepEqual(uniquePlaces([place, { ...place, title: 'Gyeongbokgung' }, { title: '서울' }]), [place])
})
