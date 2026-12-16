package com.ashwath.ffl.data.db

import androidx.room.TypeConverter
import com.ashwath.ffl.data.model.RepeatRule
import com.ashwath.ffl.data.model.Tier

class Converters {
    @TypeConverter
    fun tierToString(tier: Tier): String = tier.name

    @TypeConverter
    fun stringToTier(value: String): Tier =
        runCatching { Tier.valueOf(value) }.getOrDefault(Tier.LATER)

    @TypeConverter
    fun ruleToString(rule: RepeatRule): String = rule.name

    @TypeConverter
    fun stringToRule(value: String): RepeatRule =
        runCatching { RepeatRule.valueOf(value) }.getOrDefault(RepeatRule.DAILY)
}
