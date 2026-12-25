#!/usr/bin/env python3
"""Aggiunge a una copia dei sorgenti di AndroidAPS il servizio per Ponte Quadrante. Uso: applica.py <cartella di AndroidAPS>"""
import os, shutil, sys

qui, aaps = os.path.dirname(os.path.abspath(__file__)), sys.argv[1]
sync = os.path.join(aaps, "plugins/sync/src/androidMain")


def cambia(f, prima, dopo):
    s = open(f, encoding="utf-8").read()
    if s.count(prima) != 1:
        sys.exit(f"{f}: il punto da modificare non c'è o non è unico. Questa versione di AAPS è diversa da quella provata.")
    open(f, "w", encoding="utf-8").write(s.replace(prima, dopo))


shutil.copy(os.path.join(qui, "PonteQuadranteService.kt"), os.path.join(sync, "kotlin/app/aaps/plugins/sync/wear/wearintegration/"))
cambia(os.path.join(sync, "AndroidManifest.xml"), "        <activity\n            android:name=\".openhumans.ui.OHLoginActivity\"", """        <!-- Ponte Quadrante: temporary target and calculator result. The service checks the caller's certificate. -->
        <service
            android:name=".wear.wearintegration.PonteQuadranteService"
            android:exported="true" />

        <activity
            android:name=".openhumans.ui.OHLoginActivity\"""")
inj = os.path.join(sync, "kotlin/app/aaps/plugins/sync/di/SyncMemberInjectors.kt")
cambia(inj, "import app.aaps.plugins.sync.wear.wearintegration.DataLayerListenerServiceMobile\n",
       "import app.aaps.plugins.sync.wear.wearintegration.DataLayerListenerServiceMobile\nimport app.aaps.plugins.sync.wear.wearintegration.PonteQuadranteService\n")
cambia(inj, "    @Provides\n    @FeatureMemberInjectors\n    @IntoMap\n    @ClassKey(NSClientV3Service::class)", """    @Provides
    @FeatureMemberInjectors
    @IntoMap
    @ClassKey(PonteQuadranteService::class)
    fun bindPonteQuadranteService(injector: MembersInjector<PonteQuadranteService>): MembersInjector<*> = injector

    @Provides
    @FeatureMemberInjectors
    @IntoMap
    @ClassKey(NSClientV3Service::class)""")
print("Aggiunto.")
