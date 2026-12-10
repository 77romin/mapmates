package com.ssafy.mapmates.dao;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.ssafy.mapmates.dto.Attraction;

/** 해외 여행지: 국가·도시 목록과 해외 관광지 저장 */
@Mapper
public interface OverseasDao {
    /** 국가 목록과 국가별 관광지 수. 대한민국(KR)은 빼고 정렬 순서대로 */
    @Select("SELECT co.country_code AS code, co.name_ko AS name, co.name_en AS nameEn, "
            + "(SELECT COUNT(*) FROM attractions a WHERE a.country_code = co.country_code) AS count "
            + "FROM countries co WHERE co.country_code != 'KR' ORDER BY co.sort_order")
    List<Map<String, Object>> countries();

    @Select("<script>SELECT ci.city_id AS id, ci.country_code AS countryCode, ci.name_ko AS name, ci.name_en AS nameEn, "
            + "ci.latitude, ci.longitude, (SELECT COUNT(*) FROM attractions a WHERE a.city_id = ci.city_id) AS count "
            + "FROM cities ci<if test='countryCode != null'> WHERE ci.country_code = #{countryCode}</if> ORDER BY ci.sort_order</script>")
    List<Map<String, Object>> cities(@Param("countryCode") String countryCode);

    /** 수집 배치용 도시 목록. OverseasCity.from 으로 바꿔 쓴다 */
    @Select("SELECT city_id AS cityId, country_code AS countryCode, name_ko AS nameKo, name_en AS nameEn, latitude, longitude, "
            + "radius_km AS radiusKm FROM cities ORDER BY sort_order")
    List<Map<String, Object>> allCities();

    /** OpenTripMap 장소를 넣는다. 이미 있으면 좌표와 분류만 고친다. (이름·사진·소개 글은 보강 배치가 채운 값을 지킨다) */
    @Insert("INSERT INTO attractions (title, title_en, content_type_id, country_code, city_id, source, external_id, latitude, longitude, addr1) "
            + "VALUES (#{title}, #{titleEn}, #{contentTypeId}, #{countryCode}, #{cityId}, #{source}, #{externalId}, #{latitude}, #{longitude}, #{addr1}) "
            + "ON DUPLICATE KEY UPDATE latitude = VALUES(latitude), longitude = VALUES(longitude), content_type_id = VALUES(content_type_id), "
            + "city_id = VALUES(city_id)")
    int upsert(Attraction a);

    @Update("UPDATE attractions SET title = #{title} WHERE no = #{no}")
    int updateTitle(@Param("no") int no, @Param("title") String title);

    @Update("UPDATE attractions SET image_credit = #{credit} WHERE no = #{no}")
    int updateImageCredit(@Param("no") int no, @Param("credit") String credit);

    @Update("UPDATE attractions SET addr1 = #{addr} WHERE no = #{no}")
    int updateAddress(@Param("no") int no, @Param("addr") String addr);
}
