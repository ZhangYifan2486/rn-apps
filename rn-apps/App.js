import {Component} from "react";
import {View, Text, StyleSheet} from "react-native";
import store from "./app/store";
import {Provider} from "react-redux";
import AppNavigator from "./app/navigation/AppNavigator";
import ThemeProvider from "./app/utils/ThemeContext";

export default class App extends Component<{}> {
    constructor() {
        super();

        this.state = {
            store: store,
            show: true
        };
    }

    render() {
        if (!this.state.show) {
            return <View/>
        }
        return (
            <Provider store={this.state.store}>
                <ThemeProvider>
                    <View style={styles.container}>
                        <AppNavigator />
                    </View>
                </ThemeProvider>
            </Provider>
        );
    }
}

const styles = StyleSheet.create({
    container: {
        flex: 1,
        // Match the login screen so any unused space has no gray band.
        backgroundColor: '#f4f6fb',
    },
    text: {
        fontSize: 20,
        color: 'red',
        textAlign: 'center',
        marginTop: 50,
        fontWeight: 'bold',
    }
});
