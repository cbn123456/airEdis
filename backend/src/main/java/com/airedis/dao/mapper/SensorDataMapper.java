package com.airedis.dao.mapper;

import com.airedis.entity.SensorData;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Repository;
import java.util.List;

@Mapper
@Repository
public interface SensorDataMapper {

    @Insert("INSERT INTO sensordata (sensor_id, metric, value, record_time) VALUES (#{sensorId}, #{metric}, #{value}, NOW())")
    int insert(SensorData data);

    @Select("SELECT * FROM sensordata WHERE metric = #{metric} ORDER BY record_time DESC LIMIT 1")
    SensorData findLatestByMetric(@Param("metric") String metric);

    @Select("SELECT * FROM sensordata WHERE metric = #{metric} AND record_time >= DATE_SUB(NOW(), INTERVAL #{minutes} MINUTE) ORDER BY record_time")
    List<SensorData> findHistory(@Param("metric") String metric, @Param("minutes") int minutes);

    @Insert("<script>" +
            "INSERT INTO sensordata (sensor_id, metric, value, record_time) VALUES " +
            "<foreach collection='list' item='item' separator=','>" +
            "(#{item.sensorId}, #{item.metric}, #{item.value}, NOW())" +
            "</foreach>" +
            "</script>")
    int batchInsert(List<SensorData> list);
}
