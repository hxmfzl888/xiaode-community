package com.xiaode.community.data

// LOCAL_SHOW_V1: 发帖成功后，把新帖暂存到这里，供广场页取走显示
object PendingPost {
    @Volatile
    private var pending: MutableList<MomentOut> = mutableListOf()

    fun put(m: MomentOut) {
        synchronized(this) { pending.add(m) }
    }

    /** 取走全部待插入的帖子（取完即清空） */
    fun drain(): List<MomentOut> {
        synchronized(this) {
            if (pending.isEmpty()) return emptyList()
            val r = pending.toList()
            pending.clear()
            return r
        }
    }
}
