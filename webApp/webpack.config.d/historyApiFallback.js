// Serve index.html for any path so opening/refreshing a deep link (e.g. /SecondScreen)
// hits the SPA instead of a dev-server 404.
config.devServer = config.devServer || {};
config.devServer.historyApiFallback = true;
