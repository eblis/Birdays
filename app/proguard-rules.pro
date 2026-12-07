#
# Copyright 2017 Evgeny Timofeev
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#    http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

# Keep file names and line numbers so crash reports (Crashlytics) point at the right code.
# Libraries (Firebase, AdMob, Room, WorkManager, Compose, serialization) ship their own rules.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Annotation referenced by Play In-App Review's Kotlin extensions but not shipped; only used at compile time.
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite
