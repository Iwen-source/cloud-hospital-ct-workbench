package com.neusoft.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.neusoft.entity.Schedule;
import com.neusoft.vo.ScheduleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface ScheduleMapper extends BaseMapper<Schedule> {
    @Select("""
        <script>
        SELECT COUNT(1)
        FROM schedule s
        LEFT JOIN regist_level rl ON rl.id = s.regist_level_id
        WHERE s.work_date BETWEEN #{startDate} AND #{endDate}
          AND s.status IN ('ACTIVE', 'FULL')
          AND s.remain_quota &gt; 0
          <if test="doctorIds != null and doctorIds.size() > 0">
            AND s.doctor_id IN
            <foreach collection="doctorIds" item="doctorId" open="(" separator="," close=")">
              #{doctorId}
            </foreach>
          </if>
          <if test="departmentId != null">
            AND s.dept_id = #{departmentId}
          </if>
          <if test="doctorId != null">
            AND s.doctor_id = #{doctorId}
          </if>
          <if test="scheduleDate != null">
            AND s.work_date = #{scheduleDate}
          </if>
        </script>
        """)
    long countAvailableSchedules(
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate,
        @Param("doctorIds") List<Long> doctorIds,
        @Param("departmentId") Long departmentId,
        @Param("doctorId") Long doctorId,
        @Param("scheduleDate") LocalDate scheduleDate
    );

    @Select("""
        <script>
        SELECT
          s.schedule_id AS scheduleId,
          TO_CHAR(s.work_date, 'YYYY-MM-DD') AS workDate,
          s.time_slot AS timeSlot,
          CASE s.time_slot
            WHEN 'MORNING' THEN '上午'
            WHEN 'AFTERNOON' THEN '下午'
            WHEN 'EVENING' THEN '晚上'
            ELSE s.time_slot
          END AS timeSlotDesc,
          s.total_quota AS totalQuota,
          s.remain_quota AS remainQuota,
          s.status AS status,
          s.doctor_id AS doctorId,
          s.doctor_name AS doctorName,
          s.dept_id AS deptId,
          s.dept_name AS deptName,
          s.dept_name AS deptParentName,
          s.regist_level_id AS registLevelId,
          rl.regist_name AS registName,
          rl.regist_fee AS registFee
        FROM schedule s
        LEFT JOIN regist_level rl ON rl.id = s.regist_level_id
        WHERE s.work_date BETWEEN #{startDate} AND #{endDate}
          AND s.status IN ('ACTIVE', 'FULL')
          AND s.remain_quota &gt; 0
          <if test="doctorIds != null and doctorIds.size() > 0">
            AND s.doctor_id IN
            <foreach collection="doctorIds" item="doctorId" open="(" separator="," close=")">
              #{doctorId}
            </foreach>
          </if>
          <if test="departmentId != null">
            AND s.dept_id = #{departmentId}
          </if>
          <if test="doctorId != null">
            AND s.doctor_id = #{doctorId}
          </if>
          <if test="scheduleDate != null">
            AND s.work_date = #{scheduleDate}
          </if>
        ORDER BY ${orderBy}
        LIMIT #{limit} OFFSET #{offset}
        </script>
        """)
    List<ScheduleVO> selectAvailableSchedulesPage(
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate,
        @Param("doctorIds") List<Long> doctorIds,
        @Param("departmentId") Long departmentId,
        @Param("doctorId") Long doctorId,
        @Param("scheduleDate") LocalDate scheduleDate,
        @Param("orderBy") String orderBy,
        @Param("limit") int limit,
        @Param("offset") long offset
    );
}
