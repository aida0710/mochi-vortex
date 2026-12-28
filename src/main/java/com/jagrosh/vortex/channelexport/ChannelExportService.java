/*
 * Copyright 2026 Masaki Aida.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.jagrosh.vortex.channelexport;

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.channelexport.ChannelExport.Request;
import com.jagrosh.vortex.channelexport.ChannelExportJob.ArchiveAppearance;
import com.jagrosh.vortex.config.InvalidSettingException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.attribute.IThreadContainer;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * チャンネルのエクスポートの受け付けと、作成したエクスポートの一覧・削除。コマンドとWebの設定画面の両方から呼ぶ。
 */
public class ChannelExportService
{
    private final static Logger LOG = LoggerFactory.getLogger(ChannelExportService.class);
    // 1つのサーバーで保存しておけるエクスポートの数。超えるときは、古いものを削除してもらう
    public final static int MAX_EXPORTS_PER_GUILD = 5;
    
    private final Vortex vortex;
    private final ChannelExportConfig config;
    private final ChannelExportStore store;
    // エクスポートは、Bot全体で1件ずつ実行する（長い履歴の取得と保存で、ディスクとDiscordへのリクエストを使い切らないため）。
    // 定期処理のスレッドとも分ける（数十分かかることがあり、一時BANの解除などを待たせないため）
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> new Thread(task, "channel-export"));
    // 受け付けてから終わるまでのエクスポート。1つのサーバーで同時に受け付けるのは1件
    private final Map<Long,ChannelExportJob> jobsByGuildId = new ConcurrentHashMap<>();
    
    /**
     * @param directory エクスポートを置くディレクトリ
     */
    public ChannelExportService(Vortex vortex, ChannelExportConfig config, Path directory)
    {
        this.vortex = vortex;
        this.config = config;
        this.store = new ChannelExportStore(directory);
        store.deleteWorkspaces();
    }
    
    /**
     * @return このBotでエクスポートを使えるならtrue。ダウンロードはWebの設定画面から行うので、設定画面も有効でなければ使えない
     */
    public boolean isEnabled()
    {
        return config.enabled() && vortex.getWebConfig().enabled();
    }
    
    public ChannelExportConfig config()
    {
        return config;
    }
    
    /**
     * @return そのサーバーのエクスポートの一覧とダウンロードのページのURL
     */
    public String pageUrl(Guild guild)
    {
        return vortex.getWebConfig().publicUrl() + "/guilds/" + guild.getId() + "/channel-exports";
    }
    
    /**
     * エクスポートを受け付けて、実行の順番を待つ列に入れる。
     *
     * @param includesThreads target のスレッドも含めるならtrue。フォーラムでは、指定に関係なく投稿を含める
     * @throws InvalidSettingException 受け付けられないとき
     */
    public synchronized ChannelExport request(Member requester, GuildChannel target, boolean includesThreads)
    {
        if(!isEnabled())
            throw new InvalidSettingException("exportDisabled");
        boolean holdsMessages = target instanceof GuildMessageChannel;
        if(!holdsMessages && !(target instanceof IThreadContainer))
            throw new InvalidSettingException("exportChannelUnsupported");
        Guild guild = requester.getGuild();
        if(!ChannelExportAccess.canRead(requester, target))
            throw new InvalidSettingException("exportChannelNotReadable");
        if(!ChannelExportAccess.canRead(guild.getSelfMember(), target))
            throw new InvalidSettingException("exportBotCannotRead");
        if(jobsByGuildId.containsKey(guild.getIdLong()))
            throw new InvalidSettingException("exportAlreadyRunning");
        if(store.list(guild.getIdLong()).size() >= MAX_EXPORTS_PER_GUILD)
            throw new InvalidSettingException("exportTooMany", MAX_EXPORTS_PER_GUILD);
        if(store.storedBytes() >= config.maxStoredBytes())
            throw new InvalidSettingException("exportStorageFull");
        
        // フォーラムのように自身がメッセージを持たないチャンネルは、投稿（スレッド）を含めないと中身が無い
        boolean exportsThreads = includesThreads || !holdsMessages;
        ChannelExport queued = ChannelExport.queued(store.newId(), 
                new Request(guild.getIdLong(), target.getIdLong(), target.getName(), exportsThreads, requester.getIdLong(), requester.getEffectiveName()), 
                Instant.now().getEpochSecond());
        ChannelExportJob job = new ChannelExportJob(queued, 
                media -> new JdaExportSource(target, requester, exportsThreads, new JdaMessageConverter(media)), 
                new ArchiveAppearance(guild.getName(), new ExportLabels(vortex.localizer(guild)), 
                        vortex.getDatabase().settings.getSettings(guild).getTimezone()), 
                store, config.maxArchiveBytes());
        jobsByGuildId.put(guild.getIdLong(), job);
        worker.execute(() -> 
        {
            try
            {
                job.run();
            }
            finally
            {
                jobsByGuildId.remove(guild.getIdLong(), job);
            }
        });
        // メッセージをまとめて持ち出す操作なので、誰がどのチャンネルをエクスポートしたかをモデレーションログに残す
        vortex.getModLogger().postAlert(guild, vortex.localizer(guild).text("channelexport.alert", requester.getAsMention(), target.getAsMention()));
        return queued;
    }
    
    /**
     * @return そのメンバーが開けるエクスポート。実行中・順番待ちのものが先で、あとは新しい順
     */
    public List<ChannelExport> visibleTo(Member member)
    {
        long guildId = member.getGuild().getIdLong();
        List<ChannelExport> exports = new ArrayList<>();
        ChannelExportJob job = jobsByGuildId.get(guildId);
        // 終わった直後のエクスポートは、保存済みの一覧にも入っているので、二重に出さない
        if(job != null && store.find(guildId, job.state().id()).isEmpty())
            exports.add(job.state());
        exports.addAll(store.list(guildId));
        return exports.stream().filter(export -> ChannelExportAccess.canOpen(member, export)).toList();
    }
    
    /**
     * @return そのメンバーが開けるエクスポート。無ければ、または開けない人なら空
     */
    public Optional<ChannelExport> find(Member member, String exportId)
    {
        return visibleTo(member).stream().filter(export -> export.id().equals(exportId)).findFirst();
    }
    
    /**
     * エクスポートを削除する。実行中・順番待ちのものは取り消す。
     *
     * @return 削除または取り消したならtrue。無い、または開けない人ならfalse
     */
    public boolean delete(Member member, String exportId)
    {
        Optional<ChannelExport> found = find(member, exportId);
        if(found.isEmpty())
            return false;
        long guildId = member.getGuild().getIdLong();
        ChannelExportJob job = jobsByGuildId.get(guildId);
        if(job != null && job.state().id().equals(exportId))
        {
            job.cancel();
            // 取り消したエクスポートの片付けを待たずに、次のエクスポートを受け付けられるようにする
            jobsByGuildId.remove(guildId, job);
        }
        store.delete(found.get());
        return true;
    }
    
    /**
     * @return 完了したエクスポートのZIPファイル
     */
    public Path archiveOf(ChannelExport export)
    {
        return store.archiveOf(export);
    }
    
    /**
     * 保存期間を過ぎたエクスポートを削除する。
     */
    public void deleteExpired()
    {
        try
        {
            store.deleteCreatedBefore(Instant.now().getEpochSecond() - config.retentionSeconds());
        }
        catch(RuntimeException failure)
        {
            // 定期処理は、例外を外へ出すと次の回から実行されなくなるので、ここで記録して次の回に任せる
            LOG.error("Could not delete expired channel exports", failure);
        }
    }
}
