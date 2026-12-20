package com.sakana.reader.engine

/**
 * Lightweight, zero-dependency offline Simplified <-> Traditional Chinese converter.
 * Deduplicated 1007 distinct Simplified/Traditional character pairs (zero redundant same-char entries).
 */
object ChineseScriptConverter {

    private const val SIMP =
        "万与丑专业丛东丝丢两严丧个丰临为丽举么义乌乐乔习乡书买乱争于亏云亚产亩亲亿仅仆从仑仓仪们价众优伙会伞伟传伤伦伪体余佣侠侣侥侦侧侨侪俩俭债倾偿储儿党兰关兴养兹内冈" +
        "册写军农冢冯冲决况冻净准凉凌减凑几凤凭凯击凿刘则刚创删别剂剐剑剧劝办务动励劲劳势匀区医华协单卖卢卤卧卫却厂厅历厉压厌厕厢厦厨县参双发变叙叠叶号叹吓吗吨听启吴呐员" +
        "鸣咸响哑哗哟唤问喂呜嘘团园围国图圆圣场坏块坚坛坝坞坟坠垒垦垫堕报涂尘壮声壳处备复够梦头夸夹夺奋奖奥奸妆妇妈姜娇娱婶孙学孪宁宝实宠审宫宪宽宾寝对寻导寿将尔尝尸尽层" +
        "届属岁岂岗岛岭岳峡崭帅师帐带帮干并广庄庆应庙庞废库开异弃张弥弯弹强归当录彻征径御忆志忧怀态怂总恒恳恶恼悦悬悯惊惧惨惩惫惭惮惯爱虑懒战户扎扑执扩扫扬扰抚抛抠抡抢护" +
        "担拟拥拦拧拨择挂挚挟捞损捡换捣据掷掸掺搁搅携摄摆摇摈摊撑撵攒敌敛数斋斗断无旧时旷显昼晋晒晓晕暂术朴机杀杂权杆条来杨杰极构枢枣枪枫柜标栈栋栏树栖样档桥桦桨桩检棱椭" +
        "楼榄荣欢欧残毕毡气氢汇汉汤汹浅泪泻泼泽洁洒洼浆浇浊测济浑浓涌涛涝润涨涩淀渊渐渔渗温游湾湿溃溅沟灭滚滞满滤滥滨滩潜濒灾灿灵炉点炼炽烂烃烛烟烦烧烫烬热焕爷牵牺状犹独" +
        "狭狮狱猎猪猫献玛环现琐瑶电画畅疗疯痒痪痹痴瘫监盖盘着睁瞒砖礼祸离种积称税稳谷穷窃窑窜竖竞笔筛筹简篮篱类粮紧红约级纪纬纯纲纳纵纷纸纹纺纽线练组绅细织终绊绍经结绕绘" +
        "给络绝统继续维综绿缀缆缓编缘缚缝缩缴网罗罚罢翘耸耻职联聪肃肠肾脉脏脑脓脚脱脸腊腾肤舰舱节芦苍苏苹范茎茧荐药获营葱蓝虫虾蚂虽蚕蜡蝇蝉补袭装裤见观规觅视览觉誉计订认" +
        "讨让训议讯记讲讳讴讶许论讼讽设访证评诅识诈诉诊诋词译试诗诚话诞该详语误诱诲说诵请诸诺读课谁调谅谈谊谋谐谓谜谢谣谤谨谩谬谭贝贞负财责贤败账货质贩贪贫贬购贮贯贰贱贴" +
        "贵贷贸费贺贼贾贿资赋赌赎赏赐赔赖赞赠赢赶趋躯车轧轨轩转轮软轰轻载轿较辅辆辈辉辑输辞辩边达迁过迈运还这进远违连迟迹适选逊递遗遥邓邮邻郁郑采释里鉴针钉钓钝钟钢钩钮钱" +
        "铁钻铃铅铆银铸铺链销锁锄锅锋错锡锤锦键锯锰锻镇镜长门闪闭闯闲闻阀阁阅阐队阳阴阵阶际陆陈陨险随隐难雾静韵页顶项顺须顽顾顿颁颂预领颇颈颊频颓颗题额颜风飘飞饥饭饮饰饱" +
        "饼饲饵饶饺马驱驳驴驶驼驾骂骄验骏骑骗骚骤鱼鲁鲜鲸鸟鸡鸭鸿鹅鹰麦黄齐齿龄龙龟馆筑艺后台间挤签横触注确制粘码钥币馈周屿矿逻辐钙铜铝锌钨钛镁钠钾锂铀铲锐锈鸽鸦鹊鹤鹏鲨" +
        "鲤鲫鳗骡驰驻面饿馋馒馏馊龚龛卷愤愿慑戏澜灶炮畴瞩矫砚硕碍笋胀胁胜腻舆萧萨蒋蔼蕴虚蛮衬跃践踊闷闹"

    private const val TRAD =
        "萬與醜專業叢東絲丟兩嚴喪個豐臨為麗舉麼義烏樂喬習鄉書買亂爭於虧雲亞產畝親億僅僕從侖倉儀們價眾優夥會傘偉傳傷倫偽體餘傭俠侶僥偵側僑儕倆儉債傾償儲兒黨蘭關興養茲內岡" +
        "冊寫軍農塚馮衝決況凍淨準涼淩減湊幾鳳憑凱擊鑿劉則剛創刪別劑剮劍劇勸辦務動勵勁勞勢勻區醫華協單賣盧鹵臥衛卻廠廳歷厲壓厭廁廂廈廚縣參雙發變敘疊葉號嘆嚇嗎噸聽啟吳吶員" +
        "鳴鹹響啞嘩喲喚問餵嗚噓團園圍國圖圓聖場壞塊堅壇壩塢墳墜壘墾墊墮報塗塵壯聲殼處備復夠夢頭誇夾奪奮獎奧姦妝婦媽薑嬌娛嬸孫學孿寧寶實寵審宮憲寬賓寢對尋導壽將爾嘗屍盡層" +
        "屆屬歲豈崗島嶺嶽峽嶄帥師帳帶幫幹並廣莊慶應廟龐廢庫開異棄張彌彎彈強歸當錄徹徵徑禦憶誌憂懷態慫總恆懇惡惱悅懸憫驚懼慘懲憊慚憚慣愛慮懶戰戶紮撲執擴掃揚擾撫拋摳掄搶護" +
        "擔擬擁攔擰撥擇掛摯挾撈損撿換搗據擲撣摻擱攪攜攝擺搖擯攤撐攆攢敵斂數齋鬥斷無舊時曠顯晝晉曬曉暈暫術樸機殺雜權桿條來楊傑極構樞棗槍楓櫃標棧棟欄樹棲樣檔橋樺槳樁檢稜橢" +
        "樓欖榮歡歐殘畢氈氣氫匯漢湯洶淺淚瀉潑澤潔灑窪漿澆濁測濟渾濃湧濤澇潤漲澀澱淵漸漁滲溫遊灣濕潰濺溝滅滾滯滿濾濫濱灘潛瀕災燦靈爐點煉熾爛烴燭煙煩燒燙燼熱煥爺牽犧狀猶獨" +
        "狹獅獄獵豬貓獻瑪環現瑣瑤電畫暢療瘋癢瘓痺癡癱監蓋盤著睜瞞磚禮禍離種積稱稅穩穀窮竊窯竄豎競筆篩籌簡籃籬類糧緊紅約級紀緯純綱納縱紛紙紋紡紐線練組紳細織終絆紹經結繞繪" +
        "給絡絕統繼續維綜綠綴纜緩編緣縛縫縮繳網羅罰罷翹聳恥職聯聰肅腸腎脈臟腦膿腳脫臉臘騰膚艦艙節蘆蒼蘇蘋範莖繭薦藥獲營蔥藍蟲蝦螞雖蠶蠟蠅蟬補襲裝褲見觀規覓視覽覺譽計訂認" +
        "討讓訓議訊記講諱謳訝許論訟諷設訪證評詛識詐訴診詆詞譯試詩誠話誕該詳語誤誘誨說誦請諸諾讀課誰調諒談誼謀諧謂謎謝謠謗謹謾謬譚貝貞負財責賢敗賬貨質販貪貧貶購貯貫貳賤貼" +
        "貴貸貿費賀賊賈賄資賦賭贖賞賜賠賴讚贈贏趕趨軀車軋軌軒轉輪軟轟輕載轎較輔輛輩輝輯輸辭辯邊達遷過邁運還這進遠違連遲跡適選遜遞遺遙鄧郵鄰鬱鄭採釋裡鑒針釘釣鈍鐘鋼鉤鈕錢" +
        "鐵鑽鈴鉛鉚銀鑄鋪鏈銷鎖鋤鍋鋒錯錫錘錦鍵鋸錳鍛鎮鏡長門閃閉闖閒聞閥閣閱闡隊陽陰陣階際陸陳隕險隨隱難霧靜韻頁頂項順須頑顧頓頒頌預領頗頸頰頻頹顆題額顏風飄飛饑飯飲飾飽" +
        "餅飼餌饒餃馬驅駁驢駛駝駕罵驕驗駿騎騙騷驟魚魯鮮鯨鳥雞鴨鴻鵝鷹麥黃齊齒齡龍龜館築藝後臺間擠籤橫觸註確製黏碼鑰幣饋週嶼礦邏輻鈣銅鋁鋅鎢鈦鎂鈉鉀鋰鈾鏟銳鏽鴿鴉鵲鶴鵬鯊" +
        "鯉鯽鰻騾馳駐麵餓饞饅餾餿龔龕捲憤願懾戲瀾竈砲疇矚矯硯碩礙筍脹脅勝膩輿蕭薩蔣藹蘊虛蠻襯躍踐踴悶鬧"

    private val s2tMap: Map<Char, Char> by lazy {
        val len = minOf(SIMP.length, TRAD.length)
        HashMap<Char, Char>(len).apply {
            for (i in 0 until len) {
                val s = SIMP[i]
                val t = TRAD[i]
                if (s != t && !containsKey(s)) put(s, t)
            }
        }
    }

    private val t2sMap: Map<Char, Char> by lazy {
        val len = minOf(SIMP.length, TRAD.length)
        HashMap<Char, Char>(len).apply {
            for (i in 0 until len) {
                val s = SIMP[i]
                val t = TRAD[i]
                if (s != t && !containsKey(t)) put(t, s)
            }
        }
    }

    fun toTraditional(text: String): String {
        if (text.isEmpty()) return text
        val map = s2tMap
        val sb = StringBuilder(text.length)
        for (c in text) {
            sb.append(map[c] ?: c)
        }
        return sb.toString()
    }

    fun toSimplified(text: String): String {
        if (text.isEmpty()) return text
        val map = t2sMap
        val sb = StringBuilder(text.length)
        for (c in text) {
            sb.append(map[c] ?: c)
        }
        return sb.toString()
    }

    /**
     * Mode: 0 = original, 1 = simplified, 2 = traditional.
     */
    fun convert(text: String, mode: Int): String = when (mode) {
        1 -> toSimplified(text)
        2 -> toTraditional(text)
        else -> text
    }

    /**
     * Returns deduplicated (SIMP, TRAD) parallel strings for instant WebView DOM conversion.
     */
    fun buildJsMappingJson(): Pair<String, String> = SIMP to TRAD
}
