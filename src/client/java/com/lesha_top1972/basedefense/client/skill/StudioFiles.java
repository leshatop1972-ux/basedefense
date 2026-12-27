package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.Skill;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.io.IOException;

final class StudioFiles {
    private StudioFiles() {}
    private static Path path(Skill skill) {
        return FabricLoader.getInstance().getConfigDir().resolve("basedefense/motion/"+skill.id+".bdmotion");
    }
    static void save(Score score) throws IOException {
        Path target=path(score.skill);
        Files.createDirectories(target.getParent());
        Path temp=Files.createTempFile(target.getParent(),"motion",".tmp");
        try {
            Files.writeString(temp,score.encode());
            Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);
        } finally {Files.deleteIfExists(temp);}
    }
    static void load(){
        for(var s:Skill.values())try {
            var p=path(s);
            if(Files.isRegularFile(p)&&Files.size(p)<=131072)Score.decode(s,Files.readString(p)).apply();
        }catch(IOException|IllegalArgumentException ex){
            System.err.println("BaseDefense: cannot load "+s.id+" motion: "+ex.getMessage());
        }
    }
}
