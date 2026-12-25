import router from '@system.router';

// Il collegamento col telefono parte dalla pagina successiva: farlo subito all'avvio blocca l'orologio.
export default {
    data: {},
    onShow() {
        setTimeout(function () {
            router.replace({ uri: 'pages/main/main' });
        }, 400);
    }
};
