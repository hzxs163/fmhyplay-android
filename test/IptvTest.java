// Tests Iptv's category folding. From the project folder, after build.sh (R.java in build/):
// javac -cp $SDK/platforms/android-34/android.jar:$(ls libs/*.jar | tr "\n" :)json.jar -sourcepath src:build -d /tmp/iptv src/me/champdev/weblock/Iptv.java test/IptvTest.java && java -cp /tmp/iptv:json.jar:$SDK/platforms/android-34/android.jar me.champdev.weblock.IptvTest
package me.champdev.weblock;

public class IptvTest {
    public static void main(String[] a) {
        String got = String.join(",", Iptv.merged(new String[]{"Animation", "Kids", "Family"})) + "|" + String.join(",", Iptv.merged(new String[]{"General", "Entertainment"}))
            + "|" + String.join(",", Iptv.merged(new String[]{"Undefined"})) + "|" + String.join(",", Iptv.merged(new String[]{"Sports", "news"})) + "|" + String.join(",", Iptv.merged(new String[]{" "}));
        String want = "Kids|Entertainment|Other|Sports,News|Other";
        System.out.println(got.equals(want) ? "iptv tests passed" : "FAIL got " + got + " want " + want);
        System.exit(got.equals(want) ? 0 : 1);
    }
}
