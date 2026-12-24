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
package com.jagrosh.vortex.forum;

/**
 * 対応を管理している投稿と、そのフォーラム。
 */
record ManagedPost(ManagedForum forum, ForumPost post)
{
    ForumSupport support()
    {
        return forum.support();
    }
    
    ManagedPost with(ForumPost newPost)
    {
        return new ManagedPost(forum, newPost);
    }
}
