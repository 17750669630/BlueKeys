package io.bluekeys;

/** HID keyboard frames. High byte is the modifier mask, low byte is the usage. */
final class VoiceKeys {
    static final int LIMIT = 240;
    private static final String PLAIN = "1234567890 -=[]\\;'\u0060,./";
    private static final String SHIFT = "!@#$%^&*() _+{}|:\"~<>?";
    private static final int[] USAGES = {
        30,31,32,33,34,35,36,37,38,39,44,45,46,47,48,49,51,52,53,54,55,56
    };

    static int ascii(char c, boolean caps) {
        if (c >= 'a' && c <= 'z') return (caps ? 512 : 0) | (4 + c - 'a');
        if (c >= 'A' && c <= 'Z') return (caps ? 0 : 512) | (4 + c - 'A');
        int i = PLAIN.indexOf(c);
        if (i >= 0) return USAGES[i];
        i = SHIFT.indexOf(c);
        return i < 0 ? -1 : 512 | USAGES[i];
    }

    static boolean needsUnicode(String s) {
        for (int i=0; i<s.length(); i++) if (ascii(s.charAt(i), false)<0) return true;
        return false;
    }

    static String invalid(String s) {
        if (s.trim().isEmpty()) return "请先说话或输入文字";
        if (s.length()>LIMIT) return "每次最多 240 个字符，请分段发送";
        for (int i=0;i<s.length();i++) {
            char c=s.charAt(i);
            if (Character.isSurrogate(c) || Character.isISOControl(c) ||
                c=='\u2028' || c=='\u2029' || Character.getType(c)==Character.FORMAT)
                return "请去掉表情、扩展汉字、换行或隐藏字符";
        }
        return null;
    }

    // Give Option and the host input method time to settle on either side of
    // every four-digit unit. Never batch transitions or carry Option across units.
    static int hexDelay(int step){
        if(step==9)return 85;
        if(step==0||step==8)return 48;
        return 32;
    }
    static int hexFrame(char c,int step) {
        if (step==9) return 0;
        if ((step&1)==0) return 4<<8;
        int digit=(c >> (12-4*(step/2))) & 15;
        return (4<<8) | (digit==0 ? 39 : digit<10 ? 29+digit : digit-6);
    }

    static final class Command {
        final String label;
        final int key,mask;
        Command(String label,int key,int mask){this.label=label;this.key=key;this.mask=mask;}
    }

    // Match whole utterances only. Never infer submission from prose.
    static Command command(String phrase, boolean mac) {
        String s=phrase.trim().replaceFirst("[。！？.!?，,]+$","").trim();
        int mod=mac?8:1;
        switch(s) {
            case "复制":return new Command("复制",6,mod);
            case "粘贴":return new Command("粘贴",25,mod);
            case "全选":return new Command("全选",4,mod);
            case "撤销":return new Command("撤销",29,mod);
            case "保存":return new Command("保存",22,mod);
            case "切换应用":case "下一个应用":return new Command("切换应用",43,mac?8:4);
            case "上一个应用":return new Command("上一个应用",43,mac?10:6);
            case "停止生成":case "退出键":case "取消生成":return new Command("Esc",41,0);
            case "回车":case "按回车":return new Command("回车",40,0);
            case "退格":return new Command("退格",42,0);
            default:return null;
        }
    }
}
