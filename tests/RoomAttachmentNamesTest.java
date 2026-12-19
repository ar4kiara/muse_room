package com.ara.musestudio;
final class RoomAttachmentNamesTest {
    static void eq(String a,String b){if(!a.equals(b))throw new AssertionError("expected "+b+" got "+a);}
    public static void main(String[] args){
        eq(RoomAttachmentNames.name("inline; filename=\"attachment\"; filename*=UTF-8''test.png","image/png"),"test.png");
        eq(RoomAttachmentNames.name("inline; filename=\"attachment\"; filename*=UTF-8''Kucing%20lucu%20%2B%20Ara.png","image/png"),"Kucing lucu + Ara.png");
        eq(RoomAttachmentNames.name("attachment; filename=\"attachment\"; filename*=UTF-8''Laporan%20%C3%A9.xlsx","application/octet-stream"),"Laporan é.xlsx");
        eq(RoomAttachmentNames.name("inline; filename=\"foto.bin\"","image/jpeg"),"foto.jpg");
        eq(RoomAttachmentNames.name("inline; filename=\"foto\"","image/webp"),"foto.webp");
        eq(RoomAttachmentNames.name("inline; filename=\"foto.JPEG\"","image/jpeg"),"foto.JPEG");
        eq(RoomAttachmentNames.name("inline; filename=\"wrong.jpg\"","image/png"),"wrong.png");
        eq(RoomAttachmentNames.name("inline; filename*=UTF-8''..%2F..%2Fsecret.png","image/png"),"_.._secret.png");
        eq(RoomAttachmentNames.name(null,"image/gif"),"lampiran.gif");
        eq(RoomAttachmentNames.name("attachment; filename=\"Dokumen.pdf\"","application/octet-stream"),"Dokumen.pdf");
        String longName=RoomAttachmentNames.name("inline; filename=\""+("猫".repeat(180))+".png\"","image/png");
        if(!longName.endsWith(".png")||longName.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>190)throw new AssertionError("UTF-8 file name bound");
        System.out.println("Attachment filename, unicode, type, extension and safe path checks passed.");
    }
}
