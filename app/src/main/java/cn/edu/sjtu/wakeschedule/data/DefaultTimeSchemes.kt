package cn.edu.sjtu.wakeschedule.data

import cn.edu.sjtu.wakeschedule.data.entity.TimeSlotEntity

object DefaultTimeSchemes {

    const val SJTU_SCHEME_NAME = "SJTU 标准作息 (14节)"
    const val STANDARD_12_SCHEME_NAME = "常规高校作息 (12节)"

    /**
     * 上海交通大学官方 1-14 节上课时间表：
     * 1-4节: 08:00-08:45, 08:55-09:40, 10:00-10:45, 10:55-11:40
     * 5-6节: 12:00-12:45, 12:55-13:40
     * 7-10节: 14:00-14:45, 14:55-15:40, 16:00-16:45, 16:55-17:40
     * 11-13节: 18:00-18:45, 18:55-19:40, 19:40-20:20 (交大晚间11-13节连上至20:20)
     * 14节: 20:30-21:15
     */
    fun buildSjtu14Slots(schemeId: Long): List<TimeSlotEntity> = listOf(
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 1, startMinute = 8 * 60 + 0, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 2, startMinute = 8 * 60 + 55, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 3, startMinute = 10 * 60 + 0, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 4, startMinute = 10 * 60 + 55, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 5, startMinute = 12 * 60 + 0, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 6, startMinute = 12 * 60 + 55, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 7, startMinute = 14 * 60 + 0, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 8, startMinute = 14 * 60 + 55, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 9, startMinute = 16 * 60 + 0, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 10, startMinute = 16 * 60 + 55, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 11, startMinute = 18 * 60 + 0, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 12, startMinute = 18 * 60 + 55, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 13, startMinute = 19 * 60 + 40, durationMinutes = 40),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 14, startMinute = 20 * 60 + 30, durationMinutes = 45)
    )

    fun buildStandard12Slots(schemeId: Long): List<TimeSlotEntity> = listOf(
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 1, startMinute = 8 * 60 + 0, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 2, startMinute = 8 * 60 + 55, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 3, startMinute = 10 * 60 + 0, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 4, startMinute = 10 * 60 + 55, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 5, startMinute = 13 * 60 + 30, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 6, startMinute = 14 * 60 + 25, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 7, startMinute = 15 * 60 + 30, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 8, startMinute = 16 * 60 + 25, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 9, startMinute = 18 * 60 + 30, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 10, startMinute = 19 * 60 + 25, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 11, startMinute = 20 * 60 + 20, durationMinutes = 45),
        TimeSlotEntity(schemeId = schemeId, nodeIndex = 12, startMinute = 21 * 60 + 15, durationMinutes = 45)
    )

    /**
     * 真实格式上海交大教务网 (i.sjtu.edu.cn) kbList 示例 JSON，用于首次体验与一键演练
     */
    const val SAMPLE_SJTU_KBLIST_JSON = """
    {
      "xsxx": {
        "XM": "交大学子",
        "XNM": "2026",
        "XQM": "3"
      },
      "kbList": [
        {
          "kcmc": "数学分析 (A类)",
          "xm": "陈志明",
          "cdmc": "东上院102",
          "xqj": "1",
          "jcs": "1-2",
          "zcd": "1-16周",
          "kch_id": "MATH1201H",
          "xf": "5.0",
          "jxbmc": "MATH1201H-01"
        },
        {
          "kcmc": "数学分析 (A类)",
          "xm": "陈志明",
          "cdmc": "东上院102",
          "xqj": "3",
          "jcs": "3-4",
          "zcd": "1-16周",
          "kch_id": "MATH1201H",
          "xf": "5.0",
          "jxbmc": "MATH1201H-01"
        },
        {
          "kcmc": "程序设计思想与方法",
          "xm": "翁惠玉",
          "cdmc": "下院215",
          "xqj": "2",
          "jcs": "3-4",
          "zcd": "1-16周",
          "kch_id": "CS1501",
          "xf": "3.0",
          "jxbmc": "CS1501-03"
        },
        {
          "kcmc": "程序设计上机实验",
          "xm": "翁惠玉",
          "cdmc": "电院群楼3-204",
          "xqj": "4",
          "jcs": "7-8",
          "zcd": "2-16周(双)",
          "kch_id": "CS1501L",
          "xf": "1.0",
          "jxbmc": "CS1501L-03"
        },
        {
          "kcmc": "大学物理 (荣誉)",
          "xm": "李向亭",
          "cdmc": "中院114",
          "xqj": "2",
          "jcs": "1-2",
          "zcd": "1-16周",
          "kch_id": "PHYS1201H",
          "xf": "4.0",
          "jxbmc": "PHYS1201H-01"
        },
        {
          "kcmc": "大学物理 (荣誉)",
          "xm": "李向亭",
          "cdmc": "中院114",
          "xqj": "4",
          "jcs": "3-4",
          "zcd": "1-15周(单)",
          "kch_id": "PHYS1201H",
          "xf": "4.0",
          "jxbmc": "PHYS1201H-01"
        },
        {
          "kcmc": "线性代数",
          "xm": "王维克",
          "cdmc": "上院105",
          "xqj": "1",
          "jcs": "7-8",
          "zcd": "1-16周",
          "kch_id": "MATH1205",
          "xf": "3.0",
          "jxbmc": "MATH1205-02"
        },
        {
          "kcmc": "人工智能与深度学习导论",
          "xm": "卢策吾",
          "cdmc": "陈瑞球楼112",
          "xqj": "3",
          "jcs": "11-13",
          "zcd": "1-16周",
          "kch_id": "AI2601",
          "xf": "3.0",
          "jxbmc": "AI2601-01"
        },
        {
          "kcmc": "学术英语写作",
          "xm": "林远",
          "cdmc": "东中院3-106",
          "xqj": "5",
          "jcs": "1-2",
          "zcd": "1-16周",
          "kch_id": "FL2102",
          "xf": "2.0",
          "jxbmc": "FL2102-08"
        },
        {
          "kcmc": "赛艇与水上运动",
          "xm": "周毅",
          "cdmc": "北洋河水上基地",
          "xqj": "5",
          "jcs": "7-8",
          "zcd": "1-16周",
          "kch_id": "PE1028",
          "xf": "1.0",
          "jxbmc": "PE1028-02"
        }
      ]
    }
    """
}
